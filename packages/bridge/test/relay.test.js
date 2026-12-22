'use strict';
const test = require('node:test');
const assert = require('node:assert');
const crypto = require('crypto');
const { replayCheck, seal, open } = require('../src/relay');

const key = crypto.randomBytes(32);

test('seal/open round trip', () => {
  assert.deepStrictEqual(open(key, seal(key, { a: 1 })), { a: 1 });
  assert.throws(() => open(crypto.randomBytes(32), seal(key, { a: 1 })));
});

test('replay guard', () => {
  const st = {};
  const now = Date.now();
  const msg = { t: 'req', id: 'x', ts: now };
  const frame = seal(key, msg);
  assert.strictEqual(replayCheck(st, frame, msg, now), null);
  assert.ok(replayCheck(st, frame, msg, now + 1000), 'same frame twice is rejected');
  const other = seal(key, msg);
  assert.strictEqual(replayCheck(st, other, msg, now), null, 'new IV is fine');
  assert.ok(replayCheck(st, seal(key, {}), { ts: now - 11 * 60 * 1000 }, now), 'old timestamp rejected');
  assert.ok(replayCheck(st, seal(key, {}), {}, now), 'missing timestamp rejected');
});
