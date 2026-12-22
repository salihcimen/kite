// Internet connection: connects to the free relay on Cloudflare (services/relay/worker.js).
// Phones reach the bridge even from another network. Everything is end-to-end encrypted with AES-256-GCM;
// the key is only in the QR code, so the relay can't see the content.
const crypto = require('crypto');
const { Readable } = require('stream');
const WebSocket = require('ws');

const DEFAULT_RELAY = 'kite-relay.kiteapp.workers.dev';
// earlier default addresses (no longer served); configs that still have them move to the new one
const OLD_DEFAULT_RELAYS = ['riftremote-relay.riftremote.workers.dev', 'kite-relay.riftremote.workers.dev'];

const b64u = (buf) => buf.toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');

function ensurePairing(config) {
  let changed = false;
  if (!config.relay || typeof config.relay !== 'object') { config.relay = {}; changed = true; }
  const r = config.relay;
  if (!r.room) { r.room = b64u(crypto.randomBytes(18)); changed = true; }
  if (!r.key) { r.key = b64u(crypto.randomBytes(32)); changed = true; }
  if (!r.host || OLD_DEFAULT_RELAYS.includes(r.host)) { r.host = DEFAULT_RELAY; changed = true; }
  if (r.enabled === undefined) { r.enabled = true; changed = true; }
  return changed;
}

function keyBytes(k) { return Buffer.from(k.replace(/-/g, '+').replace(/_/g, '/'), 'base64'); }

function seal(key, obj) {
  const iv = crypto.randomBytes(12);
  const c = crypto.createCipheriv('aes-256-gcm', key, iv);
  const ct = Buffer.concat([c.update(Buffer.from(JSON.stringify(obj), 'utf8')), c.final()]);
  return Buffer.concat([iv, ct, c.getAuthTag()]).toString('base64');
}

function open(key, text) {
  const raw = Buffer.from(text, 'base64');
  if (raw.length < 29) throw new Error('kısa çerçeve');
  const iv = raw.subarray(0, 12);
  const tag = raw.subarray(raw.length - 16);
  const d = crypto.createDecipheriv('aes-256-gcm', key, iv);
  d.setAuthTag(tag);
  return JSON.parse(Buffer.concat([d.update(raw.subarray(12, raw.length - 16)), d.final()]).toString('utf8'));
}

const REPLAY_WINDOW_MS = 10 * 60 * 1000;

/** null if the request frame is fresh, otherwise a reason string */
function replayCheck(state, text, msg, now = Date.now()) {
  if (!state.seenIv) state.seenIv = new Map();
  const ts = Number(msg.ts);
  if (!Number.isFinite(ts)) return 'zaman damgası yok';
  if (Math.abs(now - ts) > REPLAY_WINDOW_MS) return 'telefonla bilgisayarın saati arasında 10 dakikadan fazla fark var';
  const iv = text.slice(0, 16); // base64 of the 12-byte IV
  if (state.seenIv.has(iv)) return 'tekrarlanan çerçeve';
  state.seenIv.set(iv, now);
  if (state.seenIv.size > 2000 || !state._ivSweep || now - state._ivSweep > 60000) {
    state._ivSweep = now;
    for (const [k, t] of state.seenIv) if (now - t > 2 * REPLAY_WINDOW_MS) state.seenIv.delete(k);
  }
  return null;
}

class RelayClient {
  constructor(bridge) {
    this.bridge = bridge;
    this.ws = null;
    this.phones = 0;
    this.connected = false;
    this.backoff = 1000;
    this.stopped = false;
  }

  get cfg() { return this.bridge.config.relay; }

  start() {
    if (!this.cfg || !this.cfg.enabled) return;
    this.key = keyBytes(this.cfg.key);
    this._connect();
  }

  stop() {
    this.stopped = true;
    clearTimeout(this._retry);
    clearInterval(this._ping);
    if (this.ws) try { this.ws.close(); } catch (_) { /* */ }
  }

  /** Clean restart when settings/keys change (closing the old socket doesn't trigger a reconnect) */
  restart() {
    this.stop();
    this.ws = null;
    this.connected = false;
    this.phones = 0;
    this.backoff = 1000;
    this.stopped = false;
    if (this.bridge.dropSecureClients) this.bridge.dropSecureClients();
    this.start();
    this.bridge.onRelayStatus && this.bridge.onRelayStatus();
  }

  _connect() {
    if (this.stopped) return;
    const url = `wss://${this.cfg.host}/ws/${this.cfg.room}?role=pc`;
    const ws = new WebSocket(url, { handshakeTimeout: 15000 });
    this.ws = ws;
    ws.on('open', () => {
      this.connected = true;
      this.backoff = 1000;
      this.bridge.onRelayStatus && this.bridge.onRelayStatus();
      clearInterval(this._ping);
      this._ping = setInterval(() => { try { ws.send('ping'); } catch (_) { /* */ } }, 25000);
    });
    ws.on('message', (data) => this._onMessage(data.toString()));
    const down = () => {
      if (this.ws !== ws) return;
      clearInterval(this._ping);
      const was = this.connected;
      this.connected = false;
      this.phones = 0;
      if (was) this.bridge.onRelayStatus && this.bridge.onRelayStatus();
      clearTimeout(this._retry);
      this._retry = setTimeout(() => this._connect(), this.backoff);
      this.backoff = Math.min(30000, this.backoff * 2);
    };
    ws.on('close', down);
    ws.on('error', () => { /* close follows */ });
  }

  _onMessage(text) {
    if (text === 'pong') return;
    if (text.startsWith('{')) {
      try {
        const m = JSON.parse(text);
        if (m._ === 'peer') {
          const before = this.phones;
          this.phones = m.phones || 0;
          if (this.phones !== before) {
            console.log(this.phones > before ? '🌐 Phone connected over the internet' : '🌐 Phone left (internet)');
            this.bridge.onRelayStatus && this.bridge.onRelayStatus();
          }
        }
      } catch (_) { /* */ }
      return;
    }
    let msg;
    try { msg = open(this.key, text); } catch (_) { return; } // frame from someone who doesn't know the key
    handleFrame(this.bridge, this, text, msg, (o) => this.send(o), 'relay');
  }

  send(obj) {
    if (!this.connected || !this.phones || !this.ws || this.ws.readyState !== 1) return;
    try { this.ws.send(seal(this.key, obj)); } catch (_) { /* */ }
  }

}

/**
 * Handles one decrypted frame from a phone. Shared by the internet relay and the encrypted
 * local socket (/e2e), so both paths behave the same. `guard` keeps replay-check state.
 */
function handleFrame(bridge, guard, text, msg, send, via) {
  if (msg.t === 'hello') {
    send({ t: 'snapshot', state: bridge.snapshotState(), settings: bridge.publicSettings(), mock: bridge.mock, via });
  } else if (msg.t === 'ping') {
    send({ t: 'pong' });
  } else if (msg.t === 'req') {
    // Replay guard: whoever carries the frames can't read them but could resend a captured one.
    // Requests carry the phone's clock (ts); each frame's random IV is accepted only once.
    const reject = replayCheck(guard, text, msg);
    if (reject) {
      console.log(`  Request rejected (${via}): ${reject}`);
      return send({ t: 'res', id: msg.id, s: 400, ct: 'application/json', b: Buffer.from(JSON.stringify({ error: reject })).toString('base64') });
    }
    bridgeRequest(bridge, msg, via).then(send).catch((e) => send({ t: 'res', id: msg.id, s: 500, ct: 'application/json', b: Buffer.from(JSON.stringify({ error: e.message })).toString('base64') }));
  }
}

// Runs the phone's HTTP request through the bridge's own handler with fake req/res objects
async function bridgeRequest(bridge, msg, via) {
  const body = msg.b ? Buffer.from(msg.b, 'base64') : Buffer.alloc(0);
  const req = Readable.from(body.length ? [body] : []);
  req.method = msg.m || 'GET';
  req.url = msg.u || '/';
  req.headers = { ...(msg.h || {}), 'x-auth': String(bridge.config.pin) };
  req.socket = { remoteAddress: via };
  const chunks = [];
  let status = 200; let headers = {};
  const res = {
    headersSent: false,
    writeHead(s, h) { status = s; headers = h || {}; this.headersSent = true; },
    setHeader(k, v) { headers[k] = v; },
    write(c) { if (c) chunks.push(Buffer.from(c)); return true; },
    end(c) { if (c) chunks.push(Buffer.from(c)); this._done(); },
    _done() {},
  };
  const done = new Promise((resolve) => { res._done = resolve; });
  await bridge._handle(req, res);
  await done;
  const ct = headers['Content-Type'] || headers['content-type'] || 'application/octet-stream';
  return { t: 'res', id: msg.id, s: status, ct, b: Buffer.concat(chunks).toString('base64') };
}

/** QR code content: the phone tries the local network first, then the relay */
function pairingUri(config, name, addresses) {
  const d = { v: 1, n: name, r: config.relay.room, k: config.relay.key, w: config.relay.host, l: addresses, p: config.port, pin: String(config.pin) };
  return 'kite://pair?d=' + b64u(Buffer.from(JSON.stringify(d), 'utf8'));
}

module.exports = { replayCheck, handleFrame, RelayClient, ensurePairing, pairingUri, seal, open, keyBytes, DEFAULT_RELAY };
