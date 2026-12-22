// Connection to the real League client (LCU API).
// The client opens HTTPS + a WAMP websocket on a random port, on 127.0.0.1 only.
// Port and password come from the lockfile or the LeagueClientUx.exe command line.
'use strict';

const fs = require('fs');
const path = require('path');
const https = require('https');
const { execFile } = require('child_process');
const { EventEmitter } = require('events');
const WebSocket = require('ws');

const { leagueDirs } = require('./riot-paths');

// LCU events forwarded to the phone (WAMP subscriptions)
const SUBSCRIPTIONS = [
  'OnJsonApiEvent_lol-gameflow_v1_gameflow-phase',
  'OnJsonApiEvent_lol-gameflow_v1_session',
  'OnJsonApiEvent_lol-matchmaking_v1_ready-check',
  'OnJsonApiEvent_lol-matchmaking_v1_search',
  'OnJsonApiEvent_lol-champ-select_v1_session',
  'OnJsonApiEvent_lol-lobby_v2_lobby',
  'OnJsonApiEvent_lol-summoner_v1_current-summoner',
  'OnJsonApiEvent_lol-chat_v1_conversations',
];

class LcuConnector extends EventEmitter {
  constructor(opts = {}) {
    super();
    this.extraLockfiles = opts.lockfiles || [];
    this.creds = null;
    this.installDir = null; // League install folder (for local sound/image files)
    this.ws = null;
    this.connected = false;
    this.agent = new https.Agent({ rejectUnauthorized: false, keepAlive: true });
    this._polling = false;
  }

  start() {
    this._poll();
    setInterval(() => this._poll(), 3000);
  }

  async _poll() {
    if (this.connected || this._polling) return;
    this._polling = true;
    try {
      const creds = await this._findCredentials();
      if (creds) await this._connect(creds);
    } catch (e) {
      // client not ready yet; try again next round
    } finally {
      this._polling = false;
    }
  }

  async _findCredentials() {
    const lockfiles = [...this.extraLockfiles, ...leagueDirs().map((d) => path.join(d, 'lockfile'))].filter((f) => fs.existsSync(f));
    // The client keeps a lockfile while it runs. Without one League is most likely closed, so ask
    // Windows for the process only every 30 s instead of starting PowerShell on every poll.
    if (!lockfiles.length && Date.now() - (this._lastProcCheck || 0) < 30000) return null;
    this._lastProcCheck = Date.now();
    // 1) The running client's command line (most reliable; avoids stale lockfiles)
    const fromProc = await this._credsFromProcess();
    if (fromProc) return fromProc;
    // 2) Lockfile
    for (const file of lockfiles) {
      try {
        const parts = fs.readFileSync(file, 'utf8').trim().split(':');
        if (parts.length >= 5) { this.installDir = path.dirname(file); return { port: Number(parts[2]), password: parts[3] }; }
      } catch (_) { /* gone */ }
    }
    return null;
  }

  _credsFromProcess() {
    return new Promise((resolve) => {
      if (process.platform !== 'win32') return resolve(null);
      const cmd = "Get-CimInstance Win32_Process -Filter \"Name='LeagueClientUx.exe'\" | Select-Object -ExpandProperty CommandLine";
      execFile('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', cmd],
        { windowsHide: true, timeout: 8000 }, (err, stdout) => {
          if (err || !stdout) return resolve(null);
          const dir = /--install-directory=([^"]+?)(?:"|\s--)/.exec(stdout);
          if (dir) this.installDir = dir[1].trim();
          const port = /--app-port=(\d+)/.exec(stdout);
          const token = /--remoting-auth-token=([\w-]+)/.exec(stdout);
          if (port && token) return resolve({ port: Number(port[1]), password: token[1] });
          if (dir) {
            try {
              const parts = fs.readFileSync(path.join(dir[1].trim(), 'lockfile'), 'utf8').split(':');
              return resolve({ port: Number(parts[2]), password: parts[3] });
            } catch (_) { /* */ }
          }
          resolve(null);
        });
    });
  }

  _authHeader(creds = this.creds) {
    return 'Basic ' + Buffer.from('riot:' + creds.password).toString('base64');
  }

  _connect(creds) {
    return new Promise((resolve, reject) => {
      const ws = new WebSocket(`wss://127.0.0.1:${creds.port}/`, {
        headers: { Authorization: this._authHeader(creds) },
        rejectUnauthorized: false,
      });
      let opened = false;
      ws.on('open', () => {
        opened = true;
        this.ws = ws;
        this.creds = creds;
        this.connected = true;
        for (const s of SUBSCRIPTIONS) ws.send(JSON.stringify([5, s]));
        this.emit('connected');
        resolve();
      });
      ws.on('message', (raw) => {
        let msg;
        try { msg = JSON.parse(raw.toString()); } catch (_) { return; }
        // [8, "OnJsonApiEvent_...", { data, eventType, uri }]
        if (Array.isArray(msg) && msg[0] === 8 && msg[2] && msg[2].uri) {
          this.emit('event', msg[2]);
        }
      });
      ws.on('close', () => {
        if (opened) {
          this.connected = false;
          this.ws = null;
          this.creds = null;
          this.emit('disconnected');
        }
      });
      ws.on('error', (e) => { if (!opened) reject(e); });
    });
  }

  /** HTTP request to the LCU. Returns { status, headers, body: Buffer } */
  request(method, urlPath, body) {
    return new Promise((resolve, reject) => {
      if (!this.creds) return reject(new Error('League client not connected'));
      const data = body === undefined || body === null ? null
        : Buffer.isBuffer(body) ? body : Buffer.from(typeof body === 'string' ? body : JSON.stringify(body));
      const req = https.request({
        host: '127.0.0.1',
        port: this.creds.port,
        path: urlPath,
        method,
        agent: this.agent,
        headers: {
          Authorization: this._authHeader(),
          Accept: 'application/json, */*',
          ...(data ? { 'Content-Type': 'application/json', 'Content-Length': data.length } : {}),
        },
        timeout: 15000,
      }, (res) => {
        const chunks = [];
        res.on('data', (c) => chunks.push(c));
        res.on('end', () => resolve({ status: res.statusCode, headers: res.headers, body: Buffer.concat(chunks) }));
      });
      req.on('timeout', () => req.destroy(new Error('League client timed out')));
      req.on('error', reject);
      if (data) req.write(data);
      req.end();
    });
  }
}

module.exports = { LcuConnector };
