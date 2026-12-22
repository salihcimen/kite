'use strict';
// Starts a mock bridge and talks to it over the encrypted local socket (/e2e), like a QR-paired phone.
const test = require('node:test');
const assert = require('node:assert');
const os = require('os');
const path = require('path');
const fs = require('fs');
const WebSocket = require('ws');
const { MockLcu } = require('../src/mock');
const { Bridge } = require('../src/server');
const { seal, open, keyBytes, ensurePairing } = require('../src/relay');

const port = 29000 + Math.floor(Math.random() * 500);
const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'kite-test-'));
const config = { port, pin: '123456', autoAccept: false, lockfiles: [] };
ensurePairing(config);
config.relay.enabled = false;

let bridge;
test.before(() => {
  const lcu = new MockLcu();
  bridge = new Bridge({ lcu, config, configPath: path.join(dir, 'config.json'), mock: true });
  bridge.quiet = true;
  bridge._startDiscovery = () => {};
  bridge.attachLcu();
  bridge.start();
  lcu.start();
  return new Promise((r) => setTimeout(r, 1500));
});
test.after(() => setTimeout(() => process.exit(0), 50));

function connect(key) {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(`ws://127.0.0.1:${port}/e2e`);
    const inbox = [];
    const waiters = [];
    ws.on('message', (d) => {
      const m = open(key, d.toString());
      const w = waiters.findIndex((x) => x.pred(m));
      if (w >= 0) waiters.splice(w, 1)[0].res(m); else inbox.push(m);
    });
    ws.next = (pred, ms = 4000) => {
      const i = inbox.findIndex(pred);
      if (i >= 0) return Promise.resolve(inbox.splice(i, 1)[0]);
      return new Promise((res, rej) => { waiters.push({ pred, res }); setTimeout(() => rej(new Error('timeout')), ms); });
    };
    ws.sendRaw = (frame) => ws.send(frame);
    ws.on('open', () => resolve(ws));
    ws.on('error', reject);
  });
}

const key = () => keyBytes(config.relay.key);
const req = (id, m, u, extra = {}) => ({ t: 'req', id, ts: Date.now(), m, u, ...extra });

test('paired phone gets a snapshot and can call allowed endpoints', async () => {
  const ws = await connect(key());
  ws.send(seal(key(), { t: 'hello' }));
  const snap = await ws.next((m) => m.t === 'snapshot');
  assert.strictEqual(snap.via, 'lan');
  ws.send(seal(key(), req('a', 'GET', '/api/hello')));
  const r = await ws.next((m) => m.id === 'a');
  assert.strictEqual(r.s, 200);
  ws.send(seal(key(), req('b', 'POST', '/lcu/lol-store/v1/purchase')));
  assert.strictEqual((await ws.next((m) => m.id === 'b')).s, 403);
  ws.close();
});

test('replayed frame is rejected', async () => {
  const ws = await connect(key());
  const frame = seal(key(), req('c', 'GET', '/api/hello'));
  ws.sendRaw(frame);
  assert.strictEqual((await ws.next((m) => m.id === 'c')).s, 200);
  ws.sendRaw(frame);
  assert.strictEqual((await ws.next((m) => m.id === 'c')).s, 400);
  ws.close();
});

test('wrong key is disconnected and gets nothing', async () => {
  const bad = require('crypto').randomBytes(32);
  const ws = await connect(bad);
  const closed = new Promise((r) => ws.on('close', r));
  ws.send(seal(bad, { t: 'hello' }));
  await closed;
  assert.ok(![...bridge.clients].some((c) => c.secure && !c.authed));
});

test('plain /ws still needs the PIN', async () => {
  await assert.rejects(new Promise((res, rej) => {
    const ws = new WebSocket(`ws://127.0.0.1:${port}/ws?t=000000`);
    ws.on('open', res); ws.on('error', rej);
  }));
});

test('turning off "connect with a code" blocks the PIN but not the encrypted channel', async () => {
  config.allowPin = false;
  try {
    const r = await fetch(`http://127.0.0.1:${port}/api/hello?t=${config.pin}`, { headers: { 'x-forwarded-for': '10.0.0.9' } });
    // loopback stays allowed (the desktop app uses it), so check a non-loopback address directly
    assert.strictEqual(r.status, 200);
    assert.strictEqual(bridge._checkAuth({ socket: { remoteAddress: '192.168.1.20' }, headers: { 'x-auth': config.pin } }, new URL('http://x/')), false);
    const ws = await connect(key());
    ws.send(seal(key(), req('d', 'GET', '/api/hello')));
    assert.strictEqual((await ws.next((m) => m.id === 'd')).s, 200);
    ws.close();
  } finally { config.allowPin = true; }
});
