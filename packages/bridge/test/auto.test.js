// Automation config validation: settings come from the phone and must never be trusted as is.
const test = require('node:test');
const assert = require('node:assert');
const { normalize, defaults, roleOf } = require('../src/auto');

test('garbage input falls back to safe defaults', () => {
  for (const bad of [null, undefined, 42, 'x', [], { ban: 'yes', pick: { roles: 'no' } }]) {
    const n = normalize(bad);
    assert.strictEqual(n.ban.on, false);
    assert.strictEqual(n.pick.on, false);
    assert.deepStrictEqual(n.customSpells, defaults().customSpells);
    assert.strictEqual(n.graceMs, 4000);
  }
});

test('champion lists keep unique positive ids, at most 10', () => {
  const n = normalize({ ban: { champs: [1, 1, '2', -3, 0, 1.5, 'x', ...Array.from({ length: 20 }, (_, i) => i + 10)] } });
  assert.deepStrictEqual(n.ban.champs.slice(0, 2), [1, 2]);
  assert.strictEqual(n.ban.champs.length, 10);
});

test('auto pick always locks in and the grace time is clamped', () => {
  assert.strictEqual(normalize({ pick: { on: true, lock: false } }).pick.lock, true);
  assert.strictEqual(normalize({ graceMs: 999999 }).graceMs, 20000);
  assert.strictEqual(normalize({ graceMs: -5 }).graceMs, 0);
});

test('custom spells: unknown, duplicate or jungle-without-Smite pairs are rejected', () => {
  const n = normalize({ customSpells: { TOP: [4, 4], MIDDLE: [4, 99999], JUNGLE: [4, 14], BOTTOM: [7, 4] } });
  assert.deepStrictEqual(n.customSpells.TOP, defaults().customSpells.TOP);
  assert.deepStrictEqual(n.customSpells.MIDDLE, defaults().customSpells.MIDDLE);
  assert.deepStrictEqual(n.customSpells.JUNGLE, defaults().customSpells.JUNGLE);
  assert.deepStrictEqual(n.customSpells.BOTTOM, [7, 4]);
});

test('custom rune pages need 9 valid perk ids', () => {
  const ok = { primaryStyleId: 8000, subStyleId: 8100, selectedPerkIds: [8005, 9111, 9104, 8014, 8139, 8135, 5008, 5008, 5001] };
  const n = normalize({ customRunes: { 103: ok, 104: { ...ok, selectedPerkIds: [1, 2] }, abc: ok } });
  assert.deepStrictEqual(Object.keys(n.customRunes), ['103']);
});

test('roleOf maps client positions', () => {
  assert.strictEqual(roleOf('utility'), 'UTILITY');
  assert.strictEqual(roleOf('MID'), 'MIDDLE');
  assert.strictEqual(roleOf(''), '');
});
