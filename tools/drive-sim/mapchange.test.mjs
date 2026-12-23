// The app's map switching rule (RegionSelector.java) and how a drive is judged by it (DECISIONS D19).
import test from 'node:test';
import assert from 'node:assert/strict';
import { mapChanges, changeFindings } from './rules.mjs';

const pack = (id, coreBounds, bounds = coreBounds) => ({ id, coreBounds, bounds });
/** One fix a second northwards, each given by its latitude. */
const north = (...lats) => lats.map((lat) => ({ lat, lon: 103.8 }));

test('two neighbouring packs: the change is asked only 2500 m inside the other core', () => {
  const a = pack('a', [1.0, 103, 1.4, 104], [0.9, 102.9, 1.5, 104.1]);
  const b = pack('b', [1.38, 103, 1.8, 104], [1.3, 102.9, 1.9, 104.1]);
  // 2500 m inside b's core is latitude 1.40248
  assert.deepEqual(mapChanges([a, b], north(1.39, 1.401, 1.402)), []);
  assert.deepEqual(mapChanges([a, b], north(1.39, 1.402, 1.403, 1.41)), [{ id: 'b', t: 2 }]);
});

test('outside the buffered bounds the map that holds the place is asked, a much smaller one inside the core at once', () => {
  const a = pack('a', [1.0, 103, 1.4, 104]);
  const b = pack('b', [1.4, 103, 1.8, 104]);
  assert.deepEqual(mapChanges([a, b], north(1.39, 1.401)), [{ id: 'b', t: 1 }]);
  const big = pack('big', [1.0, 99, 6.0, 105]);
  const small = pack('small', [1.15, 103.6, 1.48, 104.1], [1.12, 103.5, 1.51, 104.2]);
  assert.deepEqual(mapChanges([big, small], north(1.47, 1.46)), [{ id: 'small', t: 0 }]);
  // The same pair the other way round stays on the small one inside its own box
  assert.deepEqual(mapChanges([small, big], north(1.46, 1.47)), []);
});

const seen = (...list) => [{ id: 'a', t: 1 }, ...list.map(([id, t]) => ({ id, t }))];
const asked = [{ id: 'b', t: 100 }];

test('a change asked and seen within 15 s is right', () => {
  const r = changeFindings(asked, seen(['b', 115]), 'a');
  assert.deepEqual(r.failures, []);
  assert.match(r.note, /changed to b at 115 s; its rule asks for it at 100 s/);
});

test('a change asked and not seen is a finding', () => {
  assert.match(changeFindings(asked, seen(), 'a').failures.join(), /did not change to the map of b \(its rule asks for it at 100 s\)/);
});

test('a change seen more than 15 s after it was asked is a finding', () => {
  const { failures } = changeFindings(asked, seen(['b', 115.5]), 'a');
  assert.equal(failures.length, 1);
  assert.match(failures[0], /more than 15 s/);
});

test('no change asked and none seen is said, and is no finding', () => {
  // The first line of the log is the map the drive was set up with, not a change
  const r = changeFindings([], seen(), 'a');
  assert.deepEqual(r.failures, []);
  assert.match(r.note, /no map change expected on this route/);
});

test('a change the rule does not ask for is a finding', () => {
  assert.match(changeFindings([], seen(['b', 40]), 'a').failures.join(), /changed to b at 40 s, which its rule does not ask for/);
  // Before the rule asks is not asked for either
  assert.equal(changeFindings(asked, seen(['b', 40]), 'a').failures.length, 2);
});
