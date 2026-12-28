// The pack builder on small made-up extracts: the Singapore outline and its fallbacks, Singapore roads in the Peninsular pack,
// and the hold-back of a region whose limits are lost. No network: the data.gov.sg files are planted in the copy's caches.
// Run: node --test tools/maps/build-pack.test.mjs      (MAPS_TEST_ROOT=<tree> runs it on another copy of the tools)
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync, execFileSync } from 'node:child_process';
import { AREA, control, square, setup, tmp, border, way, sel, root, S, W, N, E } from './test-fixtures.mjs';
import { outlineFault } from './outline.mjs';
import { eachRecord } from './compare.mjs';

const passes = (name, opts, step) => test(name, () => {
    const s = setup(opts);
    const r = s.build(['sg']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.match(r.stdout + r.stderr, new RegExp(`Singapore outline.* step ${step}`));
    assert.equal(r.stdout.includes('WARNING sg: a fallback Singapore outline'), step > 1);
    // the 40 Singapore streets are Singapore roads, the Johor road is not
    assert.equal(s.entry('sg').roadCount, 41);
    assert.equal(s.entry('sg').homeRoadCount, 40);
    assert.equal(s.entry('sg').homeCameraCount, 3);
    assert.deepEqual(s.json('held.json').held, []);
});

const [south, east, north, west] = square(S, W, N, E);
passes('a good relation is used as it is (step 1)', {}, 1);
passes('a 300 m gap is joined (step 2)', { sides: [[[S, W], [S, E - 0.0027]], east, north, west] }, 2);
passes('a missing 5 km piece: the kept outline (step 3)', { sides: [[[S, W], [S, W + 0.055]], east, north, west] }, 3);
passes('no border pieces at all: the kept outline (step 3)', { sides: [] }, 3);
passes('a relation that closes round half the area: the kept outline (step 3)', { sides: square(S, W, S + 0.05, E) }, 3);

const heldSg = (s, r, pattern) => {
    assert.equal(r.status, 1, r.stdout + r.stderr);
    assert.match(r.stderr, pattern);
    assert.match(r.stderr, /FAILED: 1 region\(s\) held back, 1 built/);
    assert.deepEqual(s.json('held.json').held.map((h) => h.id), ['sg']);
    assert.ok(fs.existsSync(path.join(s.dist, 'my-east.zip')));
    assert.ok(!fs.existsSync(path.join(s.dist, 'sg.zip')));
};

test('kept outline also unusable: Singapore is held back, the other region is built', () => {
    for (const kept of ['not json', JSON.stringify({ areaKm2: AREA, control, rings: [south] })]) {
        const s = setup({ sides: [], kept });
        heldSg(s, s.build(['sg', 'my-east']), /HELD BACK sg: .*outline/);
    }
});

test('Singapore roads in the Peninsular pack are Singapore roads, with the data.gov.sg camera', () => {
    const s = setup();
    const r = s.build(['my-peninsular']);
    assert.equal(r.status, 0, r.stderr);
    const e = s.entry('my-peninsular');
    assert.equal(e.homeRoadCount, 1, 'only the Johor road is Malaysian');
    // Thailand is not allowed; the cameras inside Malaysia and inside Singapore stay (N8)
    assert.equal(e.homeCameraCount, 1);
    assert.equal(e.cameraCount, 4);
    assert.match(r.stdout, /Limit check SKIPPED: no reference pack for my-peninsular/);
});

test('Singapore roads marked Malaysian lose their limit: the 1% check holds the pack, its published entry stays, it is not uploaded', () => {
    const s = setup();
    const good = path.join(s.repo, 'published');
    const first = s.build(['sg', 'my-east'], good);
    assert.equal(first.status, 0, first.stderr);
    const published = s.entry('sg', good);
    // what the old maritime filter did: no road counted as Singapore
    const file = path.join(s.repo, 'tools/maps/build-pack.mjs');
    const src = fs.readFileSync(file, 'utf8');
    const planted = src.replace('w.my = !(c && outline.contains(c.lat, c.lon));', 'w.my = true;');
    assert.notEqual(planted, src, 'the plant applies');
    fs.writeFileSync(file, planted);
    const r = s.build(['sg', 'my-east', '--reference', good]);
    heldSg(s, r, /HELD BACK sg: 9\d\.\d% of the sampled points lost their limit/);
    assert.deepEqual(s.entry('sg'), published);
    assert.equal(s.json('manifest.json').packs.length, 2);

    const bin = tmp();
    // the release holds the published zips as they are
    const assets = s.json('manifest.json', good).packs.map((x) => ({ name: `${x.id}.zip`, size: x.downloadBytes, digest: `sha256:${x.sha256}` }));
    fs.writeFileSync(path.join(bin, 'assets.json'), JSON.stringify(assets));
    fs.writeFileSync(path.join(bin, 'gh'), `#!/usr/bin/env bash\ncase "$*" in "api "*) cat '${bin}/assets.json' ;; esac\n`, { mode: 0o755 });
    const p = spawnSync('bash', [path.join(s.repo, 'tools/maps/publish-maps.sh'), '--dir', s.dist, '--dry-run'],
        { encoding: 'utf8', env: { ...process.env, PATH: `${bin}:${process.env.PATH}` } });
    assert.equal(p.status, 0, p.stderr);
    assert.match(p.stdout, /sg \(Singapore\): not rebuilt, the published pack stays/);
    const uploads = p.stdout.split('\n').filter((l) => l.includes('gh release upload')).join('\n');
    assert.match(uploads, /my-east\.zip/);
    assert.ok(!uploads.includes('sg.zip'));
});

test('a new pack that keeps the limits passes the check against the published one', () => {
    const s = setup();
    const good = path.join(s.repo, 'published');
    assert.equal(s.build(['sg'], good).status, 0);
    const r = s.build(['sg', '--reference', good]);
    assert.equal(r.status, 0, r.stderr);
    assert.match(r.stdout, /0 of \d+ points lost their limit \(0\.00%\)/);
    assert.equal(execFileSync('unzip', ['-p', path.join(s.dist, 'sg.zip'), 'pack.json'], { encoding: 'utf8' }).includes('"homeRoadCount": 40'), true);
});

test('a relation bulging over a Malaysian road passes the area check; against the reference the next fallback is used (R44)', () => {
    const [south, east, , west] = square(S, W, N, E);
    const bulged = [south, east, [[N, E], [N, 103.729], [1.452, 103.729], [1.452, 103.721], [N, 103.721], [N, W]], west];
    const s = setup();
    const good = path.join(s.repo, 'published');
    assert.equal(s.build(['sg'], good).status, 0);
    s.put('tools/maps/.cache/osm-sg/sg-outline.opl', border(bulged));
    assert.match(s.build(['sg']).stdout, /Singapore outline: step 1/);
    const r = s.build(['sg', '--reference', good]);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.match(r.stdout, /Singapore outline: step 3/);
    assert.match(r.stdout + r.stderr, /change country against the reference/);
    assert.equal(s.entry('sg').homeRoadCount, 40);
});

test('the kept outline refuses a bulge over eastern Johor Bahru (R44)', () => {
    const kept = JSON.parse(fs.readFileSync(path.join(root, 'tools/maps/outlines/sg.json'), 'utf8'));
    assert.equal(outlineFault(kept.rings, kept), null);
    const big = kept.rings.reduce((a, r, i) => (r.length > kept.rings[a].length ? i : a), 0);
    const ring = kept.rings[big];
    const gap = (p) => Math.hypot(p[0] - 1.455, p[1] - 103.78);
    const near = ring.reduce((a, p, i) => (gap(p) < gap(ring[a]) ? i : a), 0);
    const wedge = [[1.462, 103.77], [1.495, 103.77], [1.495, 103.805], [1.462, 103.805]];
    for (const w of [wedge, wedge.slice().reverse()]) {
        const bent = ring.slice();
        bent.splice(near + 1, 0, ...w, ring[near]);
        assert.match(outlineFault(kept.rings.map((r, i) => (i === big ? bent : r)), kept) || 'no fault', /control points|area/);
    }
});

test('the bundle keeps a road of the box whose centre is in no state, as Malaysian (R40)', () => {
    const s = setup();
    const bridge = way(901, 'highway=primary,maxspeed=80', [[1.60, 103.60], [1.60, 103.61]]);
    s.put('tools/maps/.cache/osm-my-peninsular/sel.opl', sel + bridge + '\n');
    const out = path.join(s.repo, 'bundle');
    const r = spawnSync(process.execPath, [path.join(s.repo, 'tools/maps/build-pack.mjs'), '--bundle', '--out', out], { encoding: 'utf8' });
    assert.equal(r.status, 0, r.stdout + r.stderr);
    const limits = [];
    eachRecord(fs.readFileSync(path.join(out, 'limits.bin')), (limit, my) => limits.push([limit, my]));
    assert.deepEqual(limits.filter(([l]) => l === 80), [[80, true]]);
});

test('a restart publishes only what it built: other regions take the published entry, not an equal local zip (R42)', () => {
    const s = setup();
    const good = path.join(s.repo, 'published');
    assert.equal(s.build(['sg', 'my-east'], good).status, 0);
    const published = s.entry('sg', good);
    // an earlier local run with another sg.zip of the same data date, never published
    s.put('tools/maps/.cache/osm-sg/sel.opl', sel + way(902, 'highway=primary,maxspeed=70', [[1.36, 103.73], [1.36, 103.74]]) + '\n');
    assert.equal(s.build(['sg']).status, 0);
    assert.notEqual(s.entry('sg').sha256, published.sha256);
    const r = s.build(['my-east', '--reference', good]);
    assert.equal(r.status, 0, r.stderr);
    assert.deepEqual(s.entry('sg'), published);
    assert.deepEqual(s.json('held.json').kept, ['sg']);
});

/** A published sg, then a builder that marks every road Malaysian: the comparison holds sg back. */
function lossy(opts) {
    const s = setup(opts);
    const good = path.join(s.repo, 'published');
    assert.equal(setupGood(s, good).status, 0);
    const file = path.join(s.repo, 'tools/maps/build-pack.mjs');
    fs.writeFileSync(file, fs.readFileSync(file, 'utf8').replace('w.my = !(c && outline.contains(c.lat, c.lon));', 'w.my = true;'));
    return { ...s, good };
}
const setupGood = (s, good) => s.build(['sg'], good);
const run = (s, args, env = {}) => spawnSync(process.execPath, [path.join(s.repo, 'tools/maps/build-pack.mjs'), '--out', s.dist, 'sg', '--reference', s.good, ...args],
    { encoding: 'utf8', env: { ...process.env, ...env } });

test('accept skips only the comparison with the last good map, for the named region, and says so (R50)', () => {
    const s = lossy();
    const held = run(s, []);
    assert.equal(held.status, 1);
    assert.match(held.stderr, /If the named places really changed, run again with accept: sg/);
    assert.equal(run(s, ['--accept', 'my-east']).status, 1, 'another region');
    const r = run(s, ['--accept', 'sg']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.match(r.stdout, /sg: accepted by hand: the comparison with the last good map is skipped/);
    assert.ok(fs.existsSync(path.join(s.dist, 'sg.zip')));
    const unknown = run(s, ['--accept', 'nowhere']);
    assert.notEqual(unknown.status, 0);
    assert.match(unknown.stderr, /Unknown region id/);
    assert.equal(run(s, ['--accept', 'sg'], { GITHUB_EVENT_NAME: 'schedule' }).status, 1, 'never on the monthly run');
});

test('accept does not skip the outline checks (R50)', () => {
    const s = setup({ sides: [], kept: 'not json' });
    const r = s.build(['sg', '--accept', 'sg']);
    assert.equal(r.status, 1);
    assert.match(r.stderr, /HELD BACK sg: .*outline/);
});

test('a fallback outline on a region that is then held back is reported only as held back (R49)', () => {
    const s = lossy();
    s.put('tools/maps/.cache/osm-sg/sg-outline.opl', border([]));
    const report = path.join(s.repo, 'report.jsonl');
    const r = run(s, [], { MAPS_REPORT: report });
    assert.equal(r.status, 1, r.stdout + r.stderr);
    assert.ok(!r.stdout.includes('WARNING sg'), r.stdout);
    assert.ok(!fs.readFileSync(report, 'utf8').includes('"warning"'));
});

test('a published zip that cannot be read holds its region back and says so; accept builds it without the comparison (R51)', () => {
    const s = setup();
    const good = path.join(s.repo, 'published');
    assert.equal(s.build(['sg'], good).status, 0);
    fs.writeFileSync(path.join(good, 'sg.zip'), 'not a zip');
    const held = s.build(['sg', '--reference', good]);
    assert.equal(held.status, 1);
    assert.match(held.stderr, /HELD BACK sg: the published sg\.zip cannot be read.*run again with accept: sg/);
    const r = s.build(['sg', '--reference', good, '--accept', 'sg']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.match(r.stdout, /sg: accepted by hand/);
    assert.ok(fs.existsSync(path.join(s.dist, 'sg.zip')));
});
