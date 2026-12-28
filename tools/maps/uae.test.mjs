// The UAE map (more-regions N26, N27): English or Latin road names where a region asks for them, cameras inside the UAE only,
// one extract for one region, through the real scripts on made-up data. Run: node --test tools/maps/uae.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { spawnSync, execFileSync } from 'node:child_process';
import { root, tmp, setup, node, way } from './test-fixtures.mjs';
import { areaKm2 } from './outline.mjs';
import { decode as decodeLimits } from '../osm-limits/osm-limits.mjs';
import { decode as decodeCameras } from '../speed-cameras/cameras.mjs';

const has = (cmd) => spawnSync(cmd, ['--version'], { stdio: 'ignore' }).status === 0;
const skip = !has('osmium') && 'osmium is not installed';
const CFG = JSON.parse(fs.readFileSync(path.join(root, 'tools/maps/regions.json'), 'utf8'));

/* A made-up UAE: a square, Oman's Madha as a hole in it, Nahwa inside Madha. */

const ringOf = ([s, w, n, e]) => [[s, w], [s, e], [n, e], [n, w], [s, w]];
const AE_RINGS = [[22.6, 51.6, 26.1, 56.4], [25.25, 56.3, 25.32, 56.36], [25.26, 56.31, 25.29, 56.33]].map(ringOf);
const CONTROL = [['Dubai', 25.2, 55.27, true], ['Nahwa', 25.27, 56.32, true], ['Madha', 25.3, 56.345, false], ['Muscat', 23.6, 58.4, false]];
const KEPT = JSON.stringify({ date: '2026-12-27', areaKm2: areaKm2(AE_RINGS), control: CONTROL, rings: AE_RINGS });
function borders() {
    let id = 3000;
    const ways = AE_RINGS.flatMap((r) => r.slice(1).map((p, i) => [r[i], p]));
    const ids = ways.map(() => id++);
    return [...ways.map((pts, i) => way(ids[i], 'boundary=administrative', pts)),
        `r50 v1 Tboundary=administrative,ISO3166-1=AE M${ids.map((i) => `w${i}@outer`).join(',')}`].join('\n') + '\n';
}

const esc = (s) => [...s].map((c) => (/[A-Za-z0-9]/.test(c) ? c : `%${c.codePointAt(0).toString(16)}%`)).join('');
const ARABIC = 'شارع الشيخ زايد';
/** Three roads a little apart, north of a place: Arabic with an English name, Arabic only, Latin only. */
const namedRoads = (lat, lon) => [
    `highway=primary,maxspeed=60,name=${esc(ARABIC)},name:en=${esc('Sheikh Zayed Road')}`,
    `highway=primary,maxspeed=70,name=${esc(ARABIC)}`,
    `highway=primary,maxspeed=80,name=${esc('Al Wasl Road')}`,
].map((tags, i) => way(8000 + i, tags, [[lat + 0.01 * i, lon - 0.001], [lat + 0.01 * i, lon + 0.001]]));

const DUBAI = [25.2, 55.27];
function plant(w, id, lines) {
    const dir = `tools/maps/.cache/osm-${id}/`;
    const file = path.join(w.repo, dir, 'sel.opl');
    const before = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : '';
    w.put(dir + 'sel.opl', before + lines.join('\n') + '\n');
    if (!before) {
        for (const f of ['countries.opl', 'coast.opl', 'boundary.opl']) w.put(dir + f, '');
        w.put(dir + 'osm-date.txt', '2026-12-20T00:00:00Z\n');
    }
}
const part = (w, id, name) => execFileSync('unzip', ['-p', path.join(w.dist, `${id}.zip`), name], { maxBuffer: 1 << 28 });
/** [limit, name] of every road of a pack, by limit. */
const roads = (w, id) => decodeLimits(part(w, id, 'limits.bin')).records.map((r) => [r.limit, r.name]).sort((a, b) => a[0] - b[0]);
const cameras = (w, id) => decodeCameras(part(w, id, 'cameras.bin')).records.map((c) => `${c.lat},${c.lon}`).sort();

function built(id, lines) {
    const w = setup();
    w.put('tools/maps/outlines/ae.json', KEPT);
    plant(w, id, lines);
    if (id === 'ae') w.put('tools/maps/.cache/osm-ae/countries.opl', borders());
    const r = w.build([id]);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    return { ...w, said: r.stdout + r.stderr };
}

test('N27: in ae an Arabic road with name:en has the English name; Arabic only has none and keeps its road; Latin stays', () => {
    const w = built('ae', namedRoads(...DUBAI));
    assert.deepEqual(roads(w, 'ae'), [[60, 'Sheikh Zayed Road'], [70, ''], [80, 'Al Wasl Road']]);
});

test('N27: the same roads in a region that does not ask for it keep their names', () => {
    const w = built('nz', namedRoads(-36.85, 174.76));
    assert.deepEqual(roads(w, 'nz'), [[60, ARABIC], [70, ARABIC], [80, 'Al Wasl Road']]);
});

/* The commit before the UAE map. */
const BEFORE = '061908fc';
const git = (...args) => spawnSync('git', ['-C', root, ...args], { maxBuffer: 1 << 28 });

test('N27: every other region gives the same bytes as before on the same input', { skip: git('cat-file', '-e', `${BEFORE}^{commit}`).status !== 0 && `${BEFORE} is not in this repository` }, () => {
    const others = CFG.regions.filter((r) => r.id !== 'ae');
    const old = setup();
    for (const f of ['build-pack.mjs', 'camera-rules.mjs', 'camera-rules.json', 'outline.mjs', 'regions.json']) {
        old.put(`tools/maps/${f}`, git('show', `${BEFORE}:tools/maps/${f}`).stdout);
    }
    const file = path.join(old.repo, 'tools/maps/regions.json');
    fs.writeFileSync(file, fs.readFileSync(file, 'utf8').replace(/"landmarks": \[[^\]]*\]/, '"landmarks": [{ "name": "the middle", "lat": 1.35, "lon": 103.75 }]'));
    const now = setup();
    for (const w of [old, now]) {
        others.forEach((r) => {
            const { lat, lon } = r.id === 'sg' ? { lat: 1.33, lon: 103.75 } : r.landmarks[0];
            plant(w, r.id, [node(9000, lat + 0.001, lon, 'highway=speed_camera'), ...namedRoads(lat, lon)]);
        });
        const r = w.build(others.map((x) => x.id));
        assert.equal(r.status, 0, r.stdout + r.stderr);
    }
    for (const { id } of others) {
        for (const name of ['limits.bin', 'cameras.bin', 'mapbg.bin', 'pack.json']) assert.ok(part(old, id, name).equals(part(now, id, name)), `${id} ${name}`);
    }
});

const CAMERAS = { dubai: DUBAI, nahwa: [25.27, 56.32], madha: [25.3, 56.345], musandam: [26.1513, 56.2517], saudi: [22.5813, 53.0417], qatar: [25.3013, 51.4517] };

test('N27: cameras in Dubai and Nahwa are in the pack; in Madha, Musandam, Saudi Arabia and Qatar not, in no file', () => {
    const w = built('ae', [...Object.values(CAMERAS).map((c, i) => node(100 + i, ...c, 'highway=speed_camera')), ...namedRoads(...DUBAI)]);
    assert.deepEqual(cameras(w, 'ae'), [CAMERAS.dubai, CAMERAS.nahwa].map((c) => c.join(',')).sort());
    const kept = zlib.gunzipSync(fs.readFileSync(path.join(w.dist, 'last-good-sources.json.gz'))).toString();
    for (const at of [CAMERAS.madha, CAMERAS.musandam, CAMERAS.saudi, CAMERAS.qatar]) {
        assert.ok(!kept.includes(String(at[1])) && !w.said.includes(String(at[1])), String(at));
    }
    assert.ok(kept.includes(String(CAMERAS.nahwa[1])));
    const gate = spawnSync(process.execPath, [path.join(w.repo, 'tools/maps/camera-rules.mjs'), 'check', w.dist, 'ae'], { encoding: 'utf8' });
    assert.equal(gate.status, 0, gate.stdout + gate.stderr);
});

/* Limits above 150 (release-1-1-3 LC4, LC5): a region's maxLimit, and the format that older apps refuse. */

/** One road for each maxspeed, a little apart, north of a place. */
const limitRoads = ([lat, lon], values) => values.map((v, i) => way(8100 + i, `highway=primary,maxspeed=${v}`, [[lat + 0.01 * i, lon - 0.001], [lat + 0.01 * i, lon + 0.001]]));
const limits = (w, id) => roads(w, id).map(([limit]) => limit);
const formats = (w, id) => [JSON.parse(part(w, id, 'pack.json')).limitsFormat, w.json('manifest.json').packs.find((p) => p.id === id).limitsFormat];
const AUCKLAND = [-36.85, 174.76];

test('LC5: ae takes 160 and has none for 170 and 190', () => {
    assert.deepEqual(limits(built('ae', limitRoads(DUBAI, [160, 170, 190])), 'ae'), [0, 0, 160]);
});

test('LC5: a region without maxLimit takes 150 and has none for 160', () => {
    assert.deepEqual(limits(built('nz', limitRoads(AUCKLAND, [150, 160])), 'nz'), [0, 150]);
});

test('LC4: a pack with a limit above 150 is limitsFormat 5, one without stays 4, in pack.json and manifest', () => {
    assert.deepEqual(formats(built('ae', limitRoads(DUBAI, [60, 160])), 'ae'), [5, 5]);
    assert.deepEqual(formats(built('ae', limitRoads(DUBAI, [60, 150])), 'ae'), [4, 4]);
});

test('LC4: new 160s are not held back against a published pack without them', () => {
    const old = built('ae', limitRoads(DUBAI, [60, 'none', 'none']));
    const w = setup();
    w.put('tools/maps/outlines/ae.json', KEPT);
    plant(w, 'ae', limitRoads(DUBAI, [60, 160, 160]));
    w.put('tools/maps/.cache/osm-ae/countries.opl', borders());
    // the made-up pack has no road at the must-have places, and the published one has none there either
    const r = w.build(['--reference', old.dist, 'ae']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.match(r.stdout, /Limit check against the last published pack: 0 of [1-9]\d* points lost their limit \(0\.00%\), 0 changed/);
    assert.deepEqual(limits(w, 'ae'), [60, 160, 160]);
});

/* The commit before limits above 150. */
const BEFORE_CAP = '0b4e5d8e';

test('LC4: every region but ae gives the same bytes as before on the same input', { skip: git('cat-file', '-e', `${BEFORE_CAP}^{commit}`).status !== 0 && `${BEFORE_CAP} is not in this repository` }, () => {
    const others = CFG.regions.filter((r) => r.id !== 'ae');
    const old = setup();
    for (const f of ['maps/build-pack.mjs', 'maps/regions.json', 'osm-limits/osm-limits.mjs']) old.put(`tools/${f}`, git('show', `${BEFORE_CAP}:tools/${f}`).stdout);
    const file = path.join(old.repo, 'tools/maps/regions.json');
    fs.writeFileSync(file, fs.readFileSync(file, 'utf8').replace(/"landmarks": \[[^\]]*\]/, '"landmarks": [{ "name": "the middle", "lat": 1.35, "lon": 103.75 }]'));
    const now = setup();
    for (const w of [old, now]) {
        others.forEach((r) => {
            const { lat, lon } = r.id === 'sg' ? { lat: 1.33, lon: 103.75 } : r.landmarks[0];
            plant(w, r.id, limitRoads([lat, lon], [60, 150, 160, 200]));
        });
        const r = w.build(others.map((x) => x.id));
        assert.equal(r.status, 0, r.stdout + r.stderr);
    }
    for (const { id } of others) {
        for (const name of ['limits.bin', 'cameras.bin', 'mapbg.bin', 'pack.json']) assert.ok(part(old, id, name).equals(part(now, id, name)), `${id} ${name}`);
    }
});

/* Through fetch-extract.sh and osmium: extracts that are files on disk; one given null is refused. */

const nodeLine = (id, lat, lon) => `n${id} v1 dV c0 t2026-12-20T00:00:00Z i0 u T x${lon.toFixed(7)} y${lat.toFixed(7)}`;
/** Short roads east to west, nodes before ways as in an extract. */
const extractOf = (places) => [...places.flatMap(([lat, lon], i) => [nodeLine(10 * (i + 1), lat, lon - 0.001), nodeLine(10 * (i + 1) + 1, lat, lon + 0.001)]),
    ...places.map(([, , limit], i) => `w${i + 1} v1 dV c0 t2026-12-20T00:00:00Z i0 u Thighway=primary,maxspeed=${limit} Nn${10 * (i + 1)},n${10 * (i + 1) + 1}`)].join('\n') + '\n';
const OMAN_STRIP = [26.15, 56.25, 80]; // north of the UAE's core box, inside the border strip
function world(data) {
    const s = setup();
    s.put('tools/maps/outlines/ae.json', KEPT);
    const dir = tmp();
    const bin = tmp();
    // no waiting while a refused file is retried
    fs.writeFileSync(path.join(bin, 'sleep'), '#!/bin/sh\n', { mode: 0o755 });
    const file = path.join(s.repo, 'tools/maps/regions.json');
    const cfg = JSON.parse(fs.readFileSync(file, 'utf8'));
    for (const [key, e] of Object.entries(cfg.extracts)) {
        const pbf = path.join(dir, e.file);
        e.url = 'file://' + pbf;
        if (data[key] === null) continue;
        const opl = path.join(dir, key + '.opl');
        fs.writeFileSync(opl, extractOf(data[key] || [[0, 0, 50]]));
        execFileSync('osmium', ['cat', opl, '-o', pbf, '--output-header', 'osmosis_replication_timestamp=2026-12-20T00:00:00Z']);
        fs.writeFileSync(pbf + '.md5', `${crypto.createHash('md5').update(fs.readFileSync(pbf)).digest('hex')}  ${e.file}\n`);
    }
    fs.writeFileSync(file, JSON.stringify(cfg));
    const env = { ...process.env, PATH: `${bin}:${process.env.PATH}`, MAPS_REPORT: path.join(s.repo, 'report.jsonl'), GITHUB_STEP_SUMMARY: '', GITHUB_ACTIONS: '' };
    const extract = (ids) => spawnSync('bash', ['tools/maps/fetch-extract.sh', ...ids], { cwd: s.repo, encoding: 'utf8', env });
    const make = (ids) => spawnSync(process.execPath, [path.join(s.repo, 'tools/maps/build-pack.mjs'), '--out', s.dist, ...ids], { encoding: 'utf8', env });
    const fetched = () => Object.keys(cfg.extracts).filter((k) => fs.existsSync(path.join(s.repo, 'tools/maps/.cache', cfg.extracts[k].file)));
    return { ...s, extract, make, fetched };
}

test('N27: a run of ae alone fetches one extract and builds one region, with the roads of Oman in its border strip', { skip }, () => {
    const w = world({ 'gcc-states': [[...DUBAI, 60], OMAN_STRIP] });
    const e = w.extract(['ae']);
    assert.equal(e.status, 0, e.stdout + e.stderr);
    const b = w.make(['ae']);
    assert.equal(b.status, 0, b.stdout + b.stderr);
    assert.deepEqual(w.fetched(), ['gcc-states']);
    assert.deepEqual(w.json('manifest.json').packs.map((p) => p.id), ['ae']);
    assert.deepEqual(roads(w, 'ae').map(([limit]) => limit), [60, 80]);
});

test('N27: the gcc-states extract refused holds only ae back and is named', { skip }, () => {
    const nz = CFG.regions.find((r) => r.id === 'nz').landmarks[0];
    const w = world({ 'gcc-states': null, nz: [[nz.lat, nz.lon, 60]] });
    const e = w.extract(['ae', 'nz']);
    assert.equal(e.status, 1, e.stdout + e.stderr);
    assert.match(e.stderr, /FAILED to extract: ae$/m);
    const b = w.make(['ae', 'nz']);
    assert.equal(b.status, 1, b.stdout + b.stderr);
    assert.match(b.stderr, /HELD BACK ae: could not download gcc-states-latest\.osm\.pbf/);
    assert.deepEqual(w.json('held.json').held.map((h) => h.id), ['ae']);
    assert.deepEqual(w.json('manifest.json').packs.map((p) => p.id), ['nz']);
});
