import test from 'node:test';
import assert from 'node:assert/strict';
import { autoRoute, pointsRoute, borderRoute, expectedLimits, appLimit, CannotRun } from './route.mjs';
import { rec, cam, road, K } from './testmaps.mjs';

const map = (records, cameras = []) => ({ records, cameras });

test('a route follows the limits of the road and is the same for the same input', () => {
  const a = autoRoute(map(road()), K);
  const b = autoRoute(map(road()), K);
  assert.deepEqual(a.fixes, b.fixes);
  assert.ok(a.fixes.length >= 240 && a.fixes.length <= 360, `length ${a.fixes.length}`);
  assert.ok(expectedLimits(a.fixes).length >= 4);
});

test('a one-way road is driven in its legal direction, mirrored for the other hand', () => {
  for (const oneway of [1, 2]) {
    const r = autoRoute(map(road({ oneway })), K);
    const north = r.fixes.at(-1).lat > r.fixes[0].lat;
    assert.equal(north, oneway === 1, `oneway ${oneway}`);
    assert.ok(Math.abs(r.fixes.at(-1).heading - (oneway === 1 ? 0 : 180)) < 1);
  }
});

test('a one-way road that points against the car is never driven onto', () => {
  // Straight on from 1600 m is one-way towards a car coming from the south, whichever way its nodes are listed
  const backwards = [rec(8, 90, [[1600, 0], [4000, 0]], { oneway: 2 }), rec(8, 90, [[4000, 0], [1600, 0]], { oneway: 1 })];
  for (const against of backwards) {
    // The first road is one-way north, so nothing can be driven southbound onto it
    const r = autoRoute(map([...road({ oneway: 1 }).slice(0, 2), against]), K);
    assert.ok(!r.fixes.some((f) => f.kmh > 0 && f.limit === 90 && f.heading < 90));
  }
});

test('a pack with cameras gives a route past two of them', () => {
  const r = autoRoute(map(road({ oneway: 1 }), [cam(1500, 5, 0), cam(2900, 5, null)]), K);
  assert.equal(r.alerts, 2);
  assert.equal(r.note, '');
});

test('a route that cannot meet the wish says so', () => {
  const r = autoRoute(map([rec(1, 50, [[0, 0], [4000, 0]])]), K);
  assert.match(r.note, /wanted/);
});

test('the limit of an untagged road follows the app: 50 outside Malaysia, none inside', () => {
  assert.equal(appLimit({ limit: 0, my: false }), 50);
  assert.equal(appLimit({ limit: 0, my: true }), null);
  assert.equal(appLimit({ limit: 90, my: true }), 90);
});

test('expected limits: one entry per change, from the fix that is on the new road', () => {
  const fixes = [70, 70, 70, 60, 60, 50].map((limit, i) => ({ limit, kmh: i ? 40 : 0 }));
  assert.deepEqual(expectedLimits(fixes), [{ value: 70, from: 1, to: 3 }, { value: 60, from: 3, to: 5 }, { value: 50, from: 5, to: 6 }]);
});

test('a list of points is matched to the roads under it', () => {
  const records = road();
  const r = pointsRoute(map(records), [[1.3, 103.8], [(1300000 + 1600 * (1 / 0.111195)) / 1e6, 103.8]]);
  assert.deepEqual(expectedLimits(r.fixes).map((s) => s.value).slice(0, 2), [70, 60]);
});

test('a list of points away from every road cannot be run', () => {
  assert.throws(() => pointsRoute(map(road()), [[1.31, 103.9], [1.32, 103.9]]), CannotRun);
});

/** A road north in pieces of 500 m; the border is at 10 km. */
const longRoad = (from, to, limit = (i) => (i < 20 ? 60 : 80), my = () => false) => Array.from({ length: (to - from) / 500 }, (_, k) => {
  const i = from / 500 + k;
  return rec(100 + i, limit(i), [[i * 500, 0], [i * 500 + 250, 0], [(i + 1) * 500, 0]], { my: my(i) || limit(i) === 0 });
});
const north = (fix) => (fix.lat - 1.3) * 111195;
const line = (metres) => [[1.3 + metres / 111195, 103.79], [1.3 + metres / 111195, 103.81]];

// Two ways to know where the border is: lines both packs hold, or a kept outline of one region
const byLines = (limit) => [
  { ...map(longRoad(0, 17000, limit, () => true)), borders: [line(10000)], centre: [1.3, 103.8] },
  { ...map(longRoad(3000, 20000, limit, () => true)), borders: [line(10100), line(18000)], centre: [1.5, 103.8] },
];
const outline = [[[1.2, 103.7], [1.3 + 10000 / 111195, 103.7], [1.3 + 10000 / 111195, 103.9], [1.2, 103.9]]];
const byOutline = (limit) => [{ ...map(longRoad(0, 17000, limit)), outline }, map(longRoad(0, 20000, limit, () => true))];

for (const [kind, packs] of [['packs with a common border line', byLines], ['a region with a kept outline', byOutline]]) {
  for (const reverse of [false, true]) {
    test(`${kind}${reverse ? ', the other way' : ''}: starts within 3 km, goes 4 km on, at most 10 minutes`, () => {
      const [a, b] = packs();
      const r = reverse ? borderRoute(b, a) : borderRoute(a, b);
      const from = (fix) => (reverse ? 10000 - north(fix) : north(fix) - 10000);
      assert.ok(from(r.fixes[0]) <= 0 && from(r.fixes[0]) >= -3000, `starts ${from(r.fixes[0])}`);
      assert.ok(from(r.fixes.at(-1)) >= 4000, `ends ${from(r.fixes.at(-1))}`);
      assert.ok(r.fixes.length <= 600, `takes ${r.fixes.length} s`);
      assert.ok(Math.abs(from(r.fixes[r.crossing])) < 300, `crosses ${from(r.fixes[r.crossing])}`);
    });
  }
  test(`${kind}: the route may run over roads with no limit`, () => {
    const r = borderRoute(...packs((i) => (i === 21 || i === 22 ? 0 : 60)));
    assert.ok(r.fixes.some((f) => f.limit === null));
  });
  test(`${kind}: a border that cannot be crossed in 10 minutes cannot be run`, () => {
    assert.throws(() => borderRoute(...packs(() => 20)), (e) => e instanceof CannotRun && /10 minutes/.test(e.message));
  });
}

test('a road that lies on the driven one with another limit is avoided', () => {
  const clean = road({ oneway: 1 }).map((r) => ({ ...r, id: r.id + 100, nodes: r.nodes.map(([y, x]) => [y, x + 9000]) }));
  const beside = rec(50, 90, [[900, 1.5], [1500, 1.5]], { oneway: 1 });
  const r = autoRoute(map([...road({ oneway: 1 }), beside, ...clean]), K);
  assert.ok((r.fixes[0].lon - 103.8) * 111195 > 500, `starts ${(r.fixes[0].lon - 103.8) * 111195} m east`);
});

test('two packs that no road joins cannot be run', () => {
  const far = map([rec(9, 50, [[90000, 0], [94000, 0]])]);
  assert.throws(() => borderRoute(map(road()), far), (e) => e instanceof CannotRun && /no road joins/.test(e.message));
});

test('a route does not start where a road with another limit lies, as the app could rightly show either', () => {
  const main = [...road({ oneway: 1 }), rec(6, 50, [[4000, 0], [4800, 0]], { oneway: 1 })];
  const slip = rec(20, 90, [[0, 0], [300, 40]], { oneway: 1 });
  const r = autoRoute(map([...main, slip]), K);
  assert.ok((r.fixes[0].lat - 1.3) * 111195 > 100, `starts at ${r.fixes[0].lat}`);
  assert.equal(r.note, '');
});
