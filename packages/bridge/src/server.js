// Phone side: HTTP + WebSocket server, state, auto accept, discovery (UDP broadcast).
'use strict';
const { ChatTracker } = require('./chat');

const http = require('http');
const https = require('https');
const os = require('os');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const dgram = require('dgram');
const { WebSocketServer } = require('ws');
const { RelayClient, ensurePairing, pairingUri, handleFrame, seal, open, keyBytes } = require('./relay');
const { LolAssets } = require('./lolassets');
const { AutoPilot } = require('./auto');
const { LiveGame } = require('./live');
const { lcuAllowed } = require('./lcu-allow');
const { leagueDirs, riotClientInstalls } = require('./riot-paths');

const DISCOVERY_PORT = 28771;
const CDRAGON = 'https://raw.communitydragon.org/latest/plugins/rcp-be-lol-game-data/global/default';

// State key -> LCU uri
const STATE_URIS = {
  phase: '/lol-gameflow/v1/gameflow-phase',
  gameflow: '/lol-gameflow/v1/session',
  readyCheck: '/lol-matchmaking/v1/ready-check',
  search: '/lol-matchmaking/v1/search',
  session: '/lol-champ-select/v1/session',
  lobby: '/lol-lobby/v2/lobby',
  summoner: '/lol-summoner/v1/current-summoner',
};
const URI_TO_KEY = Object.fromEntries(Object.entries(STATE_URIS).map(([k, v]) => [v, k]));

// The LCU timer is a snapshot from the start of the phase (relative to internalNowInEpochMs).
// The phone counts "from when it got the event", so recompute the time left against now.
function validImage(b) {
  if (!b || b.length < 12) return false;
  if (b[0] === 0x89 && b[1] === 0x50 && b[2] === 0x4e && b[3] === 0x47) return true; // PNG
  if (b[0] === 0xff && b[1] === 0xd8) return true; // JPEG
  if (b.toString('ascii', 0, 4) === 'RIFF' && b.toString('ascii', 8, 12) === 'WEBP') return true;
  if (b.toString('ascii', 0, 5).trim().startsWith('<svg') || b.toString('ascii', 0, 5) === '<?xml') return true;
  return false;
}

function freshSession(s) {
  if (!s || !s.timer || !s.timer.internalNowInEpochMs) return s;
  const now = Date.now();
  const left = Math.max(0, (s.timer.adjustedTimeLeftInPhase || 0) - Math.max(0, now - s.timer.internalNowInEpochMs));
  return { ...s, timer: { ...s.timer, adjustedTimeLeftInPhase: left, internalNowInEpochMs: now } };
}

// the gameflow session can be large; send the phone only what it needs
function trimGameflow(g) {
  if (!g) return null;
  const gd = g.gameData || {};
  const q = gd.queue || {};
  return {
    gameData: {
      queue: { id: q.id, description: q.description, gameMode: q.gameMode, type: q.type },
      playerChampionSelections: gd.playerChampionSelections || [],
    },
    map: g.map ? { name: g.map.name, gameMode: g.map.gameMode } : null,
  };
}

class Bridge {
  constructor({ lcu, config, configPath, mock }) {
    this.lcu = lcu;
    this.config = config;
    this.configPath = configPath;
    this.mock = !!mock;
    this.state = { lcu: false };
    for (const k of Object.keys(STATE_URIS)) this.state[k] = null;
    this.clients = new Set();
    this.failedAuth = new Map();
    this.assetDir = path.join(path.dirname(configPath), 'cache');
    fs.mkdirSync(this.assetDir, { recursive: true });
    if (ensurePairing(this.config)) this.saveConfig();
    this.relay = new RelayClient(this);
    this._autoAcceptTimer = null;
    this.state.chat = null;
    this.chat = new ChatTracker(this);
    this.feAssets = new LolAssets();
    this.state.live = null;
    this.state.autoPlan = null;
    this.auto = new AutoPilot(this);
    this.live = new LiveGame(this);
  }

  // ---------------- state ----------------
  setKey(key, value) {
    if (key === 'gameflow') value = trimGameflow(value);
    if (key === 'lobby' && value) value = this._nameLobby(value);
    this.state[key] = value === undefined ? null : value;
    this.broadcast({ t: 'update', key, value: key === 'session' ? freshSession(this.state[key]) : this.state[key] });
    if (key === 'readyCheck') this._maybeAutoAccept();
    if (key === 'session') this.auto.onSession(this.state.session);
    if (key === 'phase') { this.auto.onPhase(this.state.phase); this.live.tick(); }
  }

  // LCU lobby members come with empty names; resolve names from puuid like the client does (cached)
  _nameLobby(lobby) {
    this._names = this._names || new Map();
    let missing = false;
    const fill = (m) => {
      if (!m || m.isBot || !m.puuid || m.gameName) return m;
      const n = this._names.get(m.puuid);
      if (n) return { ...m, gameName: n.gameName, tagLine: n.tagLine };
      missing = true;
      return m;
    };
    const out = { ...lobby, localMember: fill(lobby.localMember), members: (lobby.members || []).map(fill) };
    if (lobby.gameConfig) {
      out.gameConfig = { ...lobby.gameConfig,
        customTeam100: (lobby.gameConfig.customTeam100 || []).map(fill),
        customTeam200: (lobby.gameConfig.customTeam200 || []).map(fill) };
    }
    if (missing && !this.mock) this._resolveNames(lobby);
    return out;
  }

  async _resolveNames(lobby) {
    const all = [lobby.localMember, ...(lobby.members || []), ...((lobby.gameConfig || {}).customTeam100 || []), ...((lobby.gameConfig || {}).customTeam200 || [])];
    const todo = [...new Set(all.filter((m) => m && !m.isBot && m.puuid && !m.gameName && !this._names.has(m.puuid)).map((m) => m.puuid))];
    if (!todo.length) return;
    this._namePending = this._namePending || new Set();
    const fresh = todo.filter((p) => !this._namePending.has(p));
    if (!fresh.length) return;
    fresh.forEach((p) => this._namePending.add(p));
    await Promise.all(fresh.map(async (puuid) => {
      try {
        const r = await this.lcu.request('GET', `/lol-summoner/v2/summoners/puuid/${puuid}`);
        if (r.status === 200) {
          const j = JSON.parse(r.body.toString());
          this._names.set(puuid, { gameName: j.gameName || j.displayName || '', tagLine: j.tagLine || '' });
        }
      } catch (_) { /* */ }
      this._namePending.delete(puuid);
    }));
    if (this.state.lobby) this.setKey('lobby', this.state.lobby);
  }

  async refreshAll() {
    await Promise.all(Object.entries(STATE_URIS).map(async ([key, uri]) => {
      try {
        const r = await this.lcu.request('GET', uri);
        this.setKey(key, r.status >= 200 && r.status < 300 && r.body.length ? JSON.parse(r.body.toString()) : null);
      } catch (_) {
        this.setKey(key, null);
      }
    }));
  }

  attachLcu() {
    this.lcu.on('connected', async () => {
      console.log('✔ Connected to the League client');
      this.state.lcu = true;
      this.broadcast({ t: 'update', key: 'lcu', value: true });
      // some endpoints are ready a little late right after the client opens
      await this.refreshAll();
      this.chat.refresh();
      setTimeout(() => { this.refreshAll(); this.chat.refresh(); }, 4000);
    });
    this.lcu.on('disconnected', () => {
      console.log('✖ Lost the League client, waiting...');
      this.state.lcu = false;
      this.broadcast({ t: 'update', key: 'lcu', value: false });
      for (const k of Object.keys(STATE_URIS)) this.setKey(k, null);
      this.chat.reset();
    });
    this.lcu.on('event', ({ uri, eventType, data }) => {
      if (uri.startsWith('/lol-chat/')) { this.chat.onEvent(uri, eventType, data); return; }
      const key = URI_TO_KEY[uri];
      if (!key) return;
      const value = eventType === 'Delete' ? null : data;
      this.setKey(key, value);
      // The current client doesn't publish a separate "ready-check" event; it comes inside the search state.
      if (key === 'search') this._syncReadyCheck(value && value.readyCheck);
      if (key === 'phase') { this._refreshReadyCheck(); this.chat.refresh(); }
    });
    // Safety net: refresh the ready check regularly while searching / when a match is found.
    setInterval(() => {
      if (this.state.phase === 'Matchmaking' || this.state.phase === 'ReadyCheck') this._refreshReadyCheck();
    }, 1000);
  }

  _syncReadyCheck(rc) {
    const phase = this.state.phase;
    if (!rc || (rc.state === 'Invalid' && phase !== 'ReadyCheck')) rc = null;
    if (JSON.stringify(rc) !== JSON.stringify(this.state.readyCheck)) this.setKey('readyCheck', rc);
  }

  async _refreshReadyCheck() {
    if (this._rcBusy || !this.lcu.connected) return;
    this._rcBusy = true;
    try {
      const r = await this.lcu.request('GET', STATE_URIS.readyCheck);
      this._syncReadyCheck(r.status === 200 ? JSON.parse(r.body.toString()) : null);
    } catch (_) { /* client busy */ } finally { this._rcBusy = false; }
  }

  _maybeAutoAccept() {
    const rc = this.state.readyCheck;
    if (!this.config.autoAccept || !rc || rc.state !== 'InProgress' || rc.playerResponse !== 'None') return;
    if (this._autoAcceptTimer) return;
    this._autoAcceptTimer = setTimeout(async () => {
      this._autoAcceptTimer = null;
      const cur = this.state.readyCheck;
      if (cur && cur.state === 'InProgress' && cur.playerResponse === 'None' && this.config.autoAccept) {
        try {
          await this.lcu.request('POST', '/lol-matchmaking/v1/ready-check/accept');
          console.log('⚡ Match auto-accepted');
        } catch (e) { console.log('Auto accept failed:', e.message); }
      }
    }, 400); // short fixed delay: let the ready-check state settle
  }

  snapshotState() {
    return { ...this.state, session: freshSession(this.state.session) };
  }

  publicSettings() {
    return { autoAccept: !!this.config.autoAccept, auto: this.config.auto, today: this.auto ? this.auto.today() : null };
  }

  saveConfig() {
    fs.writeFileSync(this.configPath, JSON.stringify(this.config, null, 2));
  }

  broadcast(msg) {
    const s = JSON.stringify(msg);
    for (const ws of this.clients) {
      if (ws.readyState !== 1) continue;
      if (ws.secure) { try { ws.send(seal(ws.key, msg)); } catch (_) { /* */ } } else ws.send(s);
    }
    if (this.relay) this.relay.send(msg);
  }

  pairingUri() { return pairingUri(this.config, os.hostname(), this.localIps()); }

  /** Connection status for the desktop app / console */
  status() {
    return {
      name: os.hostname(), pin: String(this.config.pin), port: this.config.port, ips: this.localIps(),
      lcu: !!this.state.lcu, phase: this.state.phase || 'None', mock: this.mock,
      localPhones: this.clients.size,
      relay: { enabled: !!(this.config.relay && this.config.relay.enabled), connected: this.relay.connected, phones: this.relay.phones, host: this.config.relay && this.config.relay.host },
      allowPin: this.config.allowPin !== false, discovery: this.config.discovery !== false,
      pairing: this.pairingUri(), autoAccept: !!this.config.autoAccept,
    };
  }

  onRelayStatus() { this.emitStatus && this.emitStatus(); }

  // ---------------- auth ----------------
  _ip(req) { return (req.socket.remoteAddress || '').replace('::ffff:', ''); }

  _checkAuth(req, url) {
    const ip = this._ip(req);
    // "Connect with a code" can be turned off; the desktop app itself (loopback) and the
    // encrypted channels (which pass the PIN internally) keep working.
    const internal = ip === 'relay' || ip === 'lan' || ip === '127.0.0.1' || ip === '::1';
    if (this.config.allowPin === false && !internal) return false;
    const f = this.failedAuth.get(ip);
    if (f && f.count >= 8 && Date.now() - f.last < 60000) return false;
    const token = req.headers['x-auth'] || url.searchParams.get('t');
    const a = Buffer.from(String(token || ''));
    const b = Buffer.from(String(this.config.pin));
    const ok = a.length === b.length && crypto.timingSafeEqual(a, b);
    if (!ok) this.failedAuth.set(ip, { count: (f && Date.now() - f.last < 60000 ? f.count : 0) + 1, last: Date.now() });
    else this.failedAuth.delete(ip);
    return ok;
  }

  // ---------------- HTTP ----------------
  start() {
    const server = http.createServer((req, res) => this._handle(req, res).catch((e) => {
      if (!res.headersSent) { res.writeHead(500, { 'Content-Type': 'application/json' }); }
      res.end(JSON.stringify({ error: e.message }));
    }));

    const wss = new WebSocketServer({ noServer: true });
    server.on('upgrade', (req, socket, head) => {
      const url = new URL(req.url, 'http://x');
      // QR-paired phones: no PIN, every frame is AES-GCM sealed with the pairing key
      if (url.pathname === '/e2e') return wss.handleUpgrade(req, socket, head, (ws) => this._onSecureClient(ws, req));
      if (url.pathname !== '/ws' || !this._checkAuth(req, url)) {
        socket.write('HTTP/1.1 401 Unauthorized\r\n\r\n');
        return socket.destroy();
      }
      wss.handleUpgrade(req, socket, head, (ws) => this._onClient(ws, req));
    });

    server.listen(this.config.port, '0.0.0.0', () => this._printBanner());
    this.live.start();
    this._startDiscovery();
    this.relay.start();
  }

  _onClient(ws, req) {
    this.clients.add(ws);
    console.log(`📱 Phone connected (${this._ip(req)})`);
    ws.isAlive = true;
    ws.on('pong', () => { ws.isAlive = true; });
    ws.send(JSON.stringify({ t: 'snapshot', state: this.snapshotState(), settings: this.publicSettings(), mock: this.mock }));
    const ping = setInterval(() => {
      if (!ws.isAlive) return ws.terminate();
      ws.isAlive = false;
      try { ws.ping(); } catch (_) { /* */ }
    }, 15000);
    ws.on('message', (raw) => {
      // the phone may send "ping"; everything else goes over HTTP
      try { const m = JSON.parse(raw.toString()); if (m.t === 'ping') ws.send('{"t":"pong"}'); } catch (_) { /* */ }
    });
    ws.on('close', () => {
      clearInterval(ping);
      this.clients.delete(ws);
      console.log(`📱 Phone left (${this._ip(req)})`);
    });
  }

  /** Encrypted local socket. Joins `clients` only after its first frame decrypts with the pairing key. */
  _onSecureClient(ws, req) {
    const ip = this._ip(req);
    const f = this.failedAuth.get(ip);
    if (f && f.count >= 8 && Date.now() - f.last < 60000) return ws.close(4001, 'locked');
    ws.secure = true;
    ws.key = keyBytes(this.config.relay.key);
    const guard = {};
    const authTimer = setTimeout(() => { if (!ws.authed) ws.terminate(); }, 10000);
    ws.isAlive = true;
    ws.on('pong', () => { ws.isAlive = true; });
    const ping = setInterval(() => {
      if (!ws.isAlive) return ws.terminate();
      ws.isAlive = false;
      try { ws.ping(); } catch (_) { /* */ }
    }, 15000);
    ws.on('message', (raw) => {
      const text = raw.toString();
      let msg;
      try { msg = open(ws.key, text); } catch (_) {
        const g = this.failedAuth.get(ip);
        this.failedAuth.set(ip, { count: (g && Date.now() - g.last < 60000 ? g.count : 0) + 1, last: Date.now() });
        return ws.terminate();
      }
      if (!ws.authed) {
        ws.authed = true;
        clearTimeout(authTimer);
        this.clients.add(ws);
        console.log(`📱 Phone connected (${ip}, encrypted)`);
        if (this.emitStatus) this.emitStatus();
      }
      handleFrame(this, guard, text, msg, (o) => { if (ws.readyState === 1) ws.send(seal(ws.key, o)); }, 'lan');
    });
    ws.on('close', () => {
      clearInterval(ping);
      clearTimeout(authTimer);
      if (this.clients.delete(ws)) {
        console.log(`📱 Phone left (${ip})`);
        if (this.emitStatus) this.emitStatus();
      }
    });
  }

  /** Pairing key changed: encrypted sockets must pair again */
  dropSecureClients() {
    for (const ws of this.clients) if (ws.secure) try { ws.close(4002, 'pairing reset'); } catch (_) { /* */ }
  }

  async _readBody(req) {
    const chunks = [];
    for await (const c of req) chunks.push(c);
    return Buffer.concat(chunks);
  }

  _json(res, status, obj) {
    res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify(obj));
  }

  async _handle(req, res) {
    const url = new URL(req.url, 'http://x');
    if (url.pathname === '/') return this._json(res, 200, { app: 'kite' });
    if (!this._checkAuth(req, url)) return this._json(res, 401, { error: 'wrong PIN' });

    if (url.pathname === '/api/hello') {
      return this._json(res, 200, { app: 'kite', name: os.hostname(), mock: this.mock, lcu: this.state.lcu });
    }
    if (url.pathname === '/api/state') {
      return this._json(res, 200, { state: this.state, settings: this.publicSettings() });
    }
    if (url.pathname === '/api/settings' && req.method === 'POST') {
      const body = JSON.parse((await this._readBody(req)).toString() || '{}');
      if (typeof body.autoAccept === 'boolean') this.config.autoAccept = body.autoAccept;
      if (body.auto && typeof body.auto === 'object') this.auto.set(body.auto);
      this.saveConfig();
      this.emitStatus && this.emitStatus();
      this.broadcast({ t: 'settings', value: this.publicSettings() });
      this._maybeAutoAccept();
      return this._json(res, 200, this.publicSettings());
    }
    if (url.pathname === '/api/icons') return this._icons(res);
    if (url.pathname === '/api/roles') return this._json(res, 200, await this.championRoles());
    if (url.pathname === '/api/favorites') return this._json(res, 200, await this.favorites());
    if (url.pathname === '/api/launch' && req.method === 'POST') return this._launch(res);
    if (url.pathname === '/api/auto/cancel' && req.method === 'POST') {
      const body = JSON.parse((await this._readBody(req)).toString() || '{}');
      this.auto.cancel(Number(body.actionId));
      return this._json(res, 200, { ok: true });
    }
    if (url.pathname.startsWith('/lcu/')) return this._proxyLcu(req, res, url);
    if (url.pathname.startsWith('/asset/')) return this._asset(req, res, url);
    if (url.pathname.startsWith('/fe/')) return this._fe(req, res, url);
    return this._json(res, 404, { error: 'not found' });
  }

  // Starts the League client through the Riot Client (no login needed; opens directly if signed in).
  launchClient() {
    if (this.state.lcu) return { ok: true, already: true };
    if (this.mock) return { ok: true };
    if (this._launchedAt && Date.now() - this._launchedAt < 20000) return { ok: true, pending: true };
    let rc = null;
    try {
      const j = riotClientInstalls();
      const lol = this.lolDir();
      const assoc = j.associated_client || {};
      const key = lol && Object.keys(assoc).find((k) => path.resolve(k).toLowerCase() === path.resolve(lol).toLowerCase());
      rc = (key && assoc[key]) || j.rc_live || j.rc_default || null;
    } catch (_) { rc = null; }
    if (!rc || !fs.existsSync(rc)) return { ok: false, error: 'Riot Client not found' };
    try {
      const { spawn } = require('child_process');
      spawn(rc, ['--launch-product=league_of_legends', '--launch-patchline=live'], { detached: true, stdio: 'ignore' }).unref();
      this._launchedAt = Date.now();
      console.log('▶ Starting the League client');
      this._nudgeRiotClient();
      return { ok: true };
    } catch (e) {
      return { ok: false, error: 'Could not start: ' + e.message };
    }
  }

  // If the Riot Client is already open, --launch-product sometimes only brings it to the front; then
  // start League through the Riot Client's own API. Stops once the LCU connects or after ~90 s.
  _nudgeRiotClient() {
    clearInterval(this._nudgeTimer);
    const lock = path.join(process.env.LOCALAPPDATA || '', 'Riot Games', 'Riot Client', 'Config', 'lockfile');
    const https = require('https');
    let tries = 0;
    const post = (port, pass, p) => new Promise((ok) => {
      const r = https.request({ host: '127.0.0.1', port, path: p, method: 'POST', rejectUnauthorized: false,
        headers: { Authorization: 'Basic ' + Buffer.from('riot:' + pass).toString('base64'), 'Content-Length': 0 } },
      (res) => { res.resume(); ok(res.statusCode); });
      r.on('error', () => ok(0)); r.setTimeout(4000, () => { r.destroy(); ok(0); }); r.end();
    });
    this._nudgeTimer = setInterval(async () => {
      tries++;
      if (this.state.lcu || tries > 30) return clearInterval(this._nudgeTimer);
      if (tries < 3) return; // give the spawn itself a chance first
      let parts;
      try { parts = fs.readFileSync(lock, 'utf8').split(':'); } catch (_) { return; }
      const code = await post(parts[2], parts[3], '/product-launcher/v1/products/league_of_legends/patchlines/live');
      if (code >= 200 && code < 300) { console.log('▶ League started through the Riot Client'); clearInterval(this._nudgeTimer); }
    }, 3000);
  }

  _launch(res) {
    const r = this.launchClient();
    return this._json(res, r.ok ? 200 : 500, r.ok ? r : { error: r.error });
  }

  // Item/spell id -> icon path for the phone's match history (items.json is too big for the relay)
  /** Champion -> roles it's played in (TOP/JUNGLE/MIDDLE/BOTTOM/UTILITY). Cached daily, old copy when offline. */
  async championRoles() {
    if (this._roles && Date.now() - this._rolesAt < 86400000) return this._roles;
    const file = path.join(this.assetDir, 'champion-roles.json');
    let cached = null;
    try { cached = JSON.parse(fs.readFileSync(file, 'utf8')); } catch (_) { /* none */ }
    if (cached && Date.now() - (cached.t || 0) < 86400000) { this._roles = cached.roles; this._rolesAt = cached.t; return this._roles; }
    try {
      const j = JSON.parse((await fetchUrl('https://cdn.merakianalytics.com/riot/lol/resources/latest/en-US/championrates.json')).toString());
      const roles = {};
      for (const [id, r] of Object.entries(j.data || {})) {
        const max = Math.max(...Object.values(r).map((x) => x.playRate || 0));
        const list = Object.entries(r).filter(([, x]) => (x.playRate || 0) >= Math.max(0.1, max * 0.15)).sort((a, b) => b[1].playRate - a[1].playRate).map(([k]) => k);
        if (list.length) roles[id] = list;
      }
      if (Object.keys(roles).length > 50) {
        fs.mkdirSync(this.assetDir, { recursive: true });
        fs.writeFileSync(file, JSON.stringify({ t: Date.now(), roles }));
        this._roles = roles; this._rolesAt = Date.now();
        return roles;
      }
    } catch (_) { /* offline */ }
    this._roles = (cached && cached.roles) || {}; this._rolesAt = Date.now() - 86400000 + 600000; // try again in 10 min
    return this._roles;
  }

  /** Favorite champions from the client, per role (the stars in champ select). */
  async favorites() {
    if (!this.state.lcu) return {};
    try {
      const r = await this.lcu.request('GET', '/lol-settings/v2/account/LCUPreferences/lol-champ-select');
      const fav = (JSON.parse(r.body.toString()).data || {}).favorites || {};
      const key = { top: 'TOP', jungle: 'JUNGLE', middle: 'MIDDLE', bottom: 'BOTTOM', utility: 'UTILITY' };
      const out = {};
      for (const [k, v] of Object.entries(fav)) if (key[k] && Array.isArray(v)) out[key[k]] = v.map(Number).filter((n) => n > 0);
      return out;
    } catch (_) { return {}; }
  }

  async _icons(res) {
    if (!this.state.lcu) return this._json(res, 503, { error: 'League client not connected' });
    if (!this._iconMap) {
      const map = async (p) => {
        const r = await this.lcu.request('GET', p);
        if (r.status >= 400) return {};
        const out = {};
        for (const x of JSON.parse(r.body.toString())) if (x && x.id != null && x.iconPath) out[x.id] = x.iconPath;
        return out;
      };
      const [items, spells] = await Promise.all([map('/lol-game-data/assets/v1/items.json'), map('/lol-game-data/assets/v1/summoner-spells.json')]);
      if (!Object.keys(items).length) return this._json(res, 502, { error: 'could not load icons' });
      this._iconMap = { items, spells };
    }
    return this._json(res, 200, this._iconMap);
  }

  async _proxyLcu(req, res, url) {
    const sp = new URLSearchParams(url.search);
    sp.delete('t');
    const qs = sp.toString();
    const lcuPath = url.pathname.slice(4) + (qs ? '?' + qs : '');
    if (!lcuAllowed(req.method, lcuPath)) {
      console.log(`  LCU ${req.method} ${url.pathname.slice(4)} blocked (not on the allowlist)`);
      return this._json(res, 403, { error: 'this client request is not allowed' });
    }
    if (!this.state.lcu) return this._json(res, 503, { error: 'League client not connected' });
    let body = ['GET', 'HEAD', 'DELETE'].includes(req.method) ? null : await this._readBody(req);
    const act = req.method === 'PATCH' && /^\/lol-champ-select\/v1\/session\/actions\/(\d+)$/.exec(url.pathname.slice(4));
    if (act) body = await this.auto.filterAction(act[1], body);
    const r = await this.lcu.request(req.method, lcuPath, body && body.length ? body : null);
    if (r.status >= 400) console.log(`  LCU ${req.method} ${lcuPath} -> ${r.status} ${r.body.toString().slice(0, 160)}`);
    res.writeHead(r.status, { 'Content-Type': r.headers['content-type'] || 'application/json' });
    res.end(r.body);
  }

  // Champion images etc. come from the LCU (or CommunityDragon) and are cached on disk
  async _asset(req, res, url) {
    const assetPath = url.pathname.slice('/asset'.length); // /lol-game-data/assets/v1/...
    if (!/^\/lol-game-data\/assets\/[\w\-./]+$/.test(assetPath) || assetPath.includes('..')) {
      return this._json(res, 400, { error: 'invalid path' });
    }
    const file = path.join(this.assetDir, crypto.createHash('sha1').update(assetPath.toLowerCase()).digest('hex'));
    const type = assetPath.endsWith('.png') ? 'image/png' : assetPath.endsWith('.json') ? 'application/json' : 'image/jpeg';
    const isJson = assetPath.endsWith('.json');
    const send = (buf) => {
      res.writeHead(200, { 'Content-Type': type, 'Cache-Control': isJson ? 'no-cache' : 'public, max-age=2592000' });
      res.end(buf);
    };
    if (!isJson && fs.existsSync(file)) {
      const cached = fs.readFileSync(file);
      if (validImage(cached)) return send(cached);
      fs.unlink(file, () => {}); // partial/broken cache -> download again
    }

    // concurrent requests for the same image share one download
    this._inflight = this._inflight || new Map();
    const key = assetPath.toLowerCase();
    let job = this._inflight.get(key);
    if (!job) {
      job = this._loadAsset(assetPath).finally(() => this._inflight.delete(key));
      this._inflight.set(key, job);
    }
    const buf = await job.catch(() => null);
    if (!buf || (!isJson && !validImage(buf))) return this._json(res, 404, { error: 'image not found' });
    if (!isJson) {
      // atomic write: no broken file if interrupted
      const tmp = `${file}.${process.pid}.tmp`;
      fs.writeFile(tmp, buf, (e) => { if (e) return; fs.rename(tmp, file, () => {}); });
    }
    send(buf);
  }

  // Client UI sounds/images/fonts: read from the Plugins/*.wad files of the user's own League
  // install (not shipped with the app). /fe/lol-uikit/sfx-....ogg
  lolDir() {
    const fromLcu = this.lcu && this.lcu.installDir;
    if (fromLcu && fromLcu !== this.config.lolDir) { this.config.lolDir = fromLcu; this.saveConfig(); }
    if (this.config.lolDir) return this.config.lolDir;
    for (const d of leagueDirs()) {
      if (fs.existsSync(path.join(d, 'Plugins'))) return d;
    }
    return null;
  }

  _fe(req, res, url) {
    const rel = url.pathname.slice('/fe/'.length);
    if (!/^[\w\-./]+$/.test(rel) || rel.includes('..')) return this._json(res, 400, { error: 'invalid path' });
    this.feAssets.setRoot(this.lolDir());
    let a = null;
    try { a = this.feAssets.get(rel); } catch (_) { a = null; }
    if (!a) return this._json(res, 404, { error: 'not found' });
    res.writeHead(200, { 'Content-Type': a.mime, 'Cache-Control': 'public, max-age=604800', 'Content-Length': a.data.length });
    res.end(a.data);
  }

  async _loadAsset(assetPath) {
    let buf = null;
    for (let i = 0; i < 2 && !buf; i++) buf = await this._fetchAsset(assetPath).catch(() => null);
    // splash/tile: some sources lack the v1 shortcut -> use the real path from the champion data
    const m = /^\/lol-game-data\/assets\/v1\/champion-(splashes|tiles)\/(\d+)\/(\d+)\.jpg$/.exec(assetPath);
    if (!buf && m) {
      const champ = await this._championData(m[2]);
      const skins = (champ && champ.skins) || [];
      const skin = skins.find((k) => String(k.id) === m[3]) || skins[0];
      const real = skin && (m[1] === 'tiles' ? skin.tilePath : skin.splashPath);
      if (real) buf = await this._fetchAsset(real).catch(() => null);
    }
    return buf;
  }

  async _fetchAsset(assetPath) {
    if (this.state.lcu && !this.mock) {
      try {
        const r = await this.lcu.request('GET', assetPath);
        if (r.status === 200 && r.body.length) return r.body;
      } catch (_) { /* fallback */ }
    }
    return fetchUrl(CDRAGON + assetPath.replace('/lol-game-data/assets', '').toLowerCase());
  }

  async _championData(id) {
    this._champCache = this._champCache || new Map();
    if (this._champCache.has(id)) return this._champCache.get(id);
    const buf = await this._fetchAsset(`/lol-game-data/assets/v1/champions/${id}.json`);
    let data = null;
    try { data = buf ? JSON.parse(buf.toString()) : null; } catch (_) { /* */ }
    if (data) this._champCache.set(id, data);
    return data;
  }

  // ---------------- discovery ----------------
  _broadcastAddresses() {
    const out = new Set(['255.255.255.255']);
    for (const list of Object.values(os.networkInterfaces())) {
      for (const n of list || []) {
        if (n.family !== 'IPv4' || n.internal) continue;
        const ip = n.address.split('.').map(Number);
        const mask = n.netmask.split('.').map(Number);
        out.add(ip.map((b, i) => (b & mask[i]) | (~mask[i] & 255)).join('.'));
      }
    }
    return [...out];
  }

  localIps() {
    const ips = [];
    for (const list of Object.values(os.networkInterfaces())) {
      for (const n of list || []) if (n.family === 'IPv4' && !n.internal) ips.push(n.address);
    }
    return ips;
  }

  _startDiscovery() {
    const sock = dgram.createSocket({ type: 'udp4', reuseAddr: true });
    sock.on('error', () => {});
    sock.bind(() => {
      sock.setBroadcast(true);
      const beacon = () => {
        if (this.config.discovery === false) return; // turned off in settings
        const msg = Buffer.from(JSON.stringify({ app: 'kite', name: os.hostname(), port: this.config.port, lcu: this.state.lcu }));
        for (const addr of this._broadcastAddresses()) sock.send(msg, DISCOVERY_PORT, addr, () => {});
      };
      beacon();
      setInterval(beacon, 2000);
    });
  }

  _printBanner() {
    const line = '═'.repeat(52);
    console.log(`\n╔${line}╗`);
    console.log(`  KITE BRIDGE ${this.mock ? '(SIMULATION)' : ''}`);
    console.log(`╚${line}╝`);
    console.log(`  Computer    : ${os.hostname()}`);
    console.log(`  Address(es) : ${this.localIps().map((ip) => `${ip}:${this.config.port}`).join('   ') || '-'}`);
    console.log(`  PIN         : ${this.config.pin}`);
    console.log(`  Auto accept : ${this.config.autoAccept ? 'ON' : 'off'}`);
    if (!this.quiet) {
      try {
        const qr = require('qrcode');
        qr.toString(this.pairingUri(), { type: 'terminal', small: true, errorCorrectionLevel: 'L' }, (e, str) => {
          if (!e) console.log('\n  To pair, tap "Scan QR code" in the phone app and scan this:\n' + str);
        });
      } catch (_) { /* no qrcode module */ }
    }
    console.log(`\n  Or open the phone app on the same Wi-Fi; this computer shows up in the list.`);
    console.log(`  ${this.mock ? 'Simulated client running.' : 'Waiting for the League client...'}\n`);
  }
}

function fetchUrl(url, redirects = 3) {
  return new Promise((resolve) => {
    https.get(url, { timeout: 15000, headers: { 'User-Agent': 'kite-bridge' } }, (res) => {
      if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location && redirects > 0) {
        res.resume();
        return resolve(fetchUrl(new URL(res.headers.location, url).toString(), redirects - 1));
      }
      if (res.statusCode !== 200) { res.resume(); return resolve(null); }
      const chunks = [];
      res.on('data', (c) => chunks.push(c));
      res.on('end', () => resolve(Buffer.concat(chunks)));
    }).on('error', () => resolve(null)).on('timeout', function () { this.destroy(); resolve(null); });
  });
}

module.exports = { Bridge, fetchUrl, CDRAGON };
