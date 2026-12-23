// The comparison with the last good map (DECISIONS R32, R41) on made-up limits files. Run: node --test tools/maps/compare.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { encode } from '../osm-limits/osm-limits.mjs';
import { limitFaults } from './compare.mjs';

// 100 streets of 9 points in each of 10 grid cells; cell 0 is "Townsville"
const at = (cell, i, k) => [2.026 + cell * 0.09 + (i % 10) * 0.002, 102.061 + Math.floor(i / 10) * 0.002 + k * 0.0001];
const roads = [];
for (let c = 0; c < 10; c++) {
    for (let i = 0; i < 100; i++) roads.push({ id: 1 + c * 100 + i, cell: c, i, limit: 60, pts: [at(c, i, 0), at(c, i, 8)] });
}
const bin = (list) => encode(list.map((r) => ({
    id: r.id, tags: { highway: 'primary', ...(r.limit ? { maxspeed: String(r.limit) } : {}) }, my: true,
    geometry: r.pts.map(([lat, lon]) => ({ lat, lon })),
})), 20261220, [], { keepAllClasses: ['primary'], untaggedStretches: true }).buffer;
const good = bin(roads);
const places = [{ name: 'Townsville', lat: 2.035, lon: 102.07 }];
const mustHave = [{ name: 'Big Bridge', at: at(5, 3, 4) }, { name: 'No limit here before', at: [3.5, 103.5] }];
const judge = (list, ref = good) => limitFaults(ref, bin(list), { mustHave, places });
const edit = (pick, limit) => roads.map((r) => (pick(r) ? { ...r, limit } : r));

test('the same map passes', () => {
    assert.deepEqual(judge(roads).faults, []);
});

test('a few limits lost here and there pass', () => {
    assert.deepEqual(judge(edit((r) => r.i === 7, 0)).faults, []);
});

test('a town that loses its limits is named, though under 1% of the whole map is lost', () => {
    const rest = Array.from({ length: 1000 }, (_, i) => {
        const [lat, lon] = [4.01 + Math.floor(i / 40) * 0.002, 102.01 + (i % 40) * 0.002];
        return { id: 5000 + i, limit: 60, pts: [[lat, lon], [lat, lon + 0.0008]] };
    });
    const { faults, lost, points } = judge(edit((r) => r.cell === 0 && r.i < 15, 0).concat(rest), bin(roads.concat(rest)));
    assert.ok(lost / points < 0.01, `${lost}/${points}`);
    assert.equal(faults.length, 1, faults.join('\n'));
    assert.match(faults[0], /^15 of 100 sampled points lost their limit in the 5 km square at 2\.0\d+, 102\.0\d+ \(near Townsville\)/);
});

test('a square with fewer than 40 sampled points is not judged by itself', () => {
    const few = Array.from({ length: 20 }, (_, i) => ({ id: 9000 + i, limit: 60, pts: [[5.01 + i * 0.001, 102.01], [5.01 + i * 0.001, 102.011]] }));
    assert.deepEqual(limitFaults(bin(roads.concat(few)), bin(roads.concat(few.map((r, i) => (i < 9 ? { ...r, limit: 0 } : r)))), { places }).faults, []);
});

test('more than 5% of the limits changed to another is a fault', () => {
    const { faults } = judge(edit((r) => r.i < 6, 110));
    assert.equal(faults.length, 1, faults.join('\n'));
    assert.match(faults[0], /^6\.0% of the sampled points changed to another limit .*e\.g\. 2\.\d+, 102\.\d+/);
    assert.deepEqual(judge(edit((r) => r.i < 4, 110)).faults, []);
});

test('a must-have road with no limit is named', () => {
    const { faults } = judge(roads.filter((r) => !(r.cell === 5 && r.i === 3)));
    assert.deepEqual(faults, ['no limit on Big Bridge, which had one']);
});

test('points outside the given box are not compared', () => {
    const half = roads.filter((r) => r.cell < 5);
    assert.deepEqual(limitFaults(good, bin(half), { within: [2.0, 102.0, 2.45, 102.2] }).faults, []);
});
