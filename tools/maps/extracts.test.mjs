// Maps that hold the neighbour country's roads in their box (more-regions N22 to N24): one test per row of N22.8, through the
// real scripts and osmium on made-up extracts served from disk. Run: node --test tools/maps/extracts.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync, execFileSync } from 'node:child_process';
import { root, tmp, setup, way } from './test-fixtures.mjs';
import { containsPoint } from './outline.mjs';
import { eachRecord } from './compare.mjs';
import { decode } from '../speed-cameras/cameras.mjs';

const has = (cmd) => spawnSync(cmd, ['--version'], { stdio: 'ignore' }).status === 0;
const skip = !has('osmium') && 'osmium is not installed';
const CFG = JSON.parse(fs.readFileSync(path.join(root, 'tools/maps/regions.json'), 'utf8'));
const region = (id) => CFG.regions.find((r) => r.id === id);
const extractsOf = (r) => [].concat(r.extract);
const NORDIC = CFG.regions.filter((r) => ['DK', 'NO', 'SE'].includes(r.countryCode)).map((r) => r.id);
const inBox = ([s, w, n, e], lat, lon) => lat >= s && lat <= n && lon >= w && lon <= e;

/* Made-up extracts: OPL with versions and times, sorted as Geofabrik's are, so that osmium treats them as real ones. */

const stamp = (day) => `2026-12-${String(day).padStart(2, '0')}T00:00:00Z`;
const nodeLine = (id, lat, lon, { v = 1, day = 1, tags = '' } = {}) =>
    `n${id} v${v} dV c0 t${stamp(day)} i0 u T${tags} x${lon.toFixed(7)} y${lat.toFixed(7)}`;
const wayLine = (id, tags, nodes, { v = 1, day = 1 } = {}) => `w${id} v${v} dV c0 t${stamp(day)} i0 u T${tags} N${nodes.map((n) => 'n' + n).join(',')}`;
/** A short road east to west at a place, with its two nodes. */
const road = (id, lat, lon, limit, opt = {}) => [nodeLine(id * 10, lat, lon - 0.001, opt), nodeLine(id * 10 + 1, lat, lon + 0.001, opt),
    wayLine(id, `highway=primary,maxspeed=${limit}`, [id * 10, id * 10 + 1], opt)];
const sorted = (lines) => {
    const key = (l) => ['nwr'.indexOf(l[0]), Number(l.slice(1, l.indexOf(' ')))];
    return [...lines].sort((a, b) => key(a)[0] - key(b)[0] || key(a)[1] - key(b)[1]).join('\n') + '\n';
};
const camera = (id, lat, lon) => nodeLine(id, lat, lon, { tags: 'highway=speed_camera' });

/**
 * A copy of the tools whose extracts are files on disk. data: { extract key: { lines, day } }; a key given null is refused
 * (its file is not there). Every extract the builder knows and is not named holds one road far out at sea.
 */
function world(data, s = setup()) {
    const dir = tmp();
    const bin = tmp();
    // no waiting while a refused file is retried
    fs.writeFileSync(path.join(bin, 'sleep'), '#!/bin/sh\n', { mode: 0o755 });
    const file = path.join(s.repo, 'tools/maps/regions.json');
    const cfg = JSON.parse(fs.readFileSync(file, 'utf8'));
    for (const [i, [key, e]] of Object.entries(cfg.extracts).entries()) {
        const { lines = road(900000 + i, 0, 0, 50), day = 20 } = data[key] || {};
        const pbf = path.join(dir, e.file);
        e.url = 'file://' + pbf;
        if (data[key] === null) continue;
        const opl = path.join(dir, key + '.opl');
        fs.writeFileSync(opl, sorted(lines));
        execFileSync('osmium', ['cat', opl, '-o', pbf, '--output-header', `osmosis_replication_timestamp=${stamp(day)}`]);
        fs.writeFileSync(pbf + '.md5', `${crypto.createHash('md5').update(fs.readFileSync(pbf)).digest('hex')}  ${e.file}\n`);
    }
    fs.writeFileSync(file, JSON.stringify(cfg));
    const env = { ...process.env, PATH: `${bin}:${process.env.PATH}`, MAPS_REPORT: path.join(s.repo, 'report.jsonl'), GITHUB_STEP_SUMMARY: '', GITHUB_ACTIONS: '' };
    const extract = (ids, more = {}) => spawnSync('bash', ['tools/maps/fetch-extract.sh', ...ids], { cwd: s.repo, encoding: 'utf8', env: { ...env, ...more } });
    const make = (ids) => spawnSync(process.execPath, [path.join(s.repo, 'tools/maps/build-pack.mjs'), '--out', s.dist, ...ids], { encoding: 'utf8', env });
    const run = (ids) => {
        const e = extract(ids);
        assert.equal(e.status, 0, e.stdout + e.stderr);
        const b = make(ids);
        assert.equal(b.status, 0, b.stdout + b.stderr);
    };
    const part = (id, name) => execFileSync('unzip', ['-p', path.join(s.dist, `${id}.zip`), name], { maxBuffer: 1 << 28 });
    const records = (id) => {
        const out = [];
        eachRecord(part(id, 'limits.bin'), (limit, my, nodes) => out.push({ limit, nodes: nodes.map(([a, b]) => [a / 1e6, b / 1e6]) }));
        return out;
    };
    /** The limits of the roads within about 500 m of a place. */
    const at = (id, lat, lon) => records(id).filter((r) => r.nodes.some(([a, b]) => Math.abs(a - lat) < 0.005 && Math.abs(b - lon) < 0.005)).map((r) => r.limit);
    const cameras = (id) => decode(part(id, 'cameras.bin')).records.map((c) => `${c.lat},${c.lon}`).sort();
    const cached = (key) => fs.existsSync(path.join(s.repo, 'tools/maps/.cache', cfg.extracts[key].file));
    return { ...s, extract, make, run, part, records, at, cameras, cached };
}

/* The places of N22.8: the real boxes, one made-up main road at each, in the extract of its own country only. */

const PLACES = [['København', 'dk', 55.6867, 12.5701], ['Malmö', 'se', 55.6053, 13.0002], ['Göteborg', 'se', 57.7072, 11.9668],
    ['Bodø', 'no', 67.2827, 14.3751], ['Narvik', 'no', 68.4385, 17.4273], ['Oslo', 'no', 59.9133, 10.739], ['Karlstad', 'se', 59.3809, 13.5027],
    ['Östersund', 'se', 63.1792, 14.6357], ['Trondheim', 'no', 63.4305, 10.3951]];
let places;
function placesWorld() {
    if (places) return places;
    const data = {};
    PLACES.forEach(([, country, lat, lon], i) => (data[country] ||= { lines: [] }).lines.push(...road(100 + i, lat, lon, 60)));
    places = world(data);
    places.run(NORDIC);
    return places;
}

test('N22: every map whose box holds a place has its main road, with the limit', { skip }, () => {
    const w = placesWorld();
    for (const [name, , lat, lon] of PLACES) {
        const holding = NORDIC.filter((i) => inBox(region(i).bounds, lat, lon));
        assert.ok(holding.some((i) => inBox(region(i).coreBounds, lat, lon)), `a core holds ${name}`);
        for (const id of holding) assert.deepEqual(w.at(id, lat, lon), [60], `${id} at ${name}`);
    }
});

// the app's classes name android.content.Context, so the SDK's jar is needed to compile them
const androidJar = () => {
    const dir = path.join(process.env.ANDROID_HOME || path.join(os.homedir(), 'Android/Sdk'), 'platforms');
    return fs.existsSync(dir) ? fs.readdirSync(dir).map((p) => path.join(dir, p, 'android.jar')).filter((f) => fs.existsSync(f)).sort().pop() : undefined;
};
const noJava = (!has('javac') && 'javac is not installed') || (!androidJar() && 'no android.jar of the Android SDK');

/** The app's own RegionSelector and PackMeta, compiled from app/, asked for each line "lat lon active id id". */
function selector(lines) {
    const dir = tmp();
    const driver = path.join(dir, 'Drive.java');
    const metas = NORDIC.map((id) => {
        const r = region(id);
        const box = (b) => `new double[]{${b.join(',')}}`;
        return `        all.put("${id}", new PackMeta("${id}", "${id}", "", 0, 4, 2, 1, 0, 0, 0, 0, "", "", ${box(r.coreBounds)}, ${box(r.bounds)}, null, null, "", null, null, false));`;
    });
    fs.writeFileSync(driver, `package com.zkerhub.link.app;
public class Drive {
    public static void main(String[] args) throws Exception {
        java.util.Map<String, PackMeta> all = new java.util.HashMap<>();
${metas.join('\n')}
        java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
        for (String line; (line = in.readLine()) != null; ) {
            String[] p = line.split(" ");
            java.util.List<PackMeta> installed = new java.util.ArrayList<>();
            for (int i = 3; i < p.length; i++) installed.add(all.get(p[i]));
            System.out.println(RegionSelector.pick(Double.parseDouble(p[0]), Double.parseDouble(p[1]), p[2].equals("-") ? null : p[2], installed));
        }
    }
}
`);
    // app/build.sh writes this one
    const made = path.join(dir, 'com/zkerhub/link/app/AppBuild.java');
    fs.mkdirSync(path.dirname(made), { recursive: true });
    fs.writeFileSync(made, 'package com.zkerhub.link.app; final class AppBuild { static final String LABEL = ""; static final int CODE = 0; static final boolean DEBUG = false; }\n');
    execFileSync('javac', ['-nowarn', '-encoding', 'utf8', '-d', dir, '-classpath', androidJar(), '-sourcepath', `${path.join(root, 'app/src')}${path.delimiter}${dir}`, driver], { stdio: 'pipe' });
    return execFileSync('java', ['-cp', dir, 'com.zkerhub.link.app.Drive'], { input: lines.join('\n') + '\n', encoding: 'utf8' }).trim().split('\n');
}

test('N22: with any two maps installed, the one the app picks at a place has the road', { skip: skip || noJava }, () => {
    const w = placesWorld();
    const asked = [];
    for (const [name, , lat, lon] of PLACES) {
        for (const a of NORDIC) {
            for (const b of NORDIC) {
                if (a === b || ![a, b].some((id) => inBox(region(id).bounds, lat, lon))) continue;
                asked.push({ name, lat, lon, line: `${lat} ${lon} ${a} ${a} ${b}` }, { name, lat, lon, line: `${lat} ${lon} - ${a} ${b}` });
            }
        }
    }
    const picked = selector(asked.map((x) => x.line));
    assert.equal(picked.length, asked.length);
    const limits = new Map();
    const wrong = asked.filter((x, i) => {
        const key = `${picked[i]} ${x.name}`;
        if (!limits.has(key)) limits.set(key, String(w.at(picked[i], x.lat, x.lon)));
        return limits.get(key) !== '60';
    });
    assert.deepEqual(wrong.map((x) => `${x.name}: ${x.line}`).slice(0, 5), []);
});

test('N22: every part takes the Danish and Swedish extract where its box reaches into that country', () => {
    for (const code of ['DK', 'SE']) {
        const { rings } = JSON.parse(fs.readFileSync(path.join(root, `tools/maps/outlines/${code.toLowerCase()}.json`), 'utf8'));
        for (const id of NORDIC) {
            const reaches = rings.some((ring) => ring.some(([lat, lon]) => inBox(region(id).bounds, lat, lon)))
                || containsPoint(rings, region(id).bounds[0], region(id).bounds[1]);
            // the box of no-vest reaches Danish waters only, north of Jutland: no road of Denmark is there
            if (reaches && !(code === 'DK' && id === 'no-vest')) assert.ok(extractsOf(region(id)).includes(code.toLowerCase()), `${id} reaches into ${code}`);
        }
    }
    for (const id of NORDIC) assert.equal(extractsOf(region(id))[0], region(id).countryCode.toLowerCase(), id);
});

// around Halden, on the border: in the boxes of Norway Østlandet and of Sweden Götaland West
const BORDER = [59.12, 11.6];

test('N22: a road over the border that is in both extracts is in the pack once', { skip }, () => {
    const shared = road(500, ...BORDER, 70);
    const w = world({ no: { lines: [...shared, ...road(501, 59.2, 11.3, 80)] }, se: { lines: [...shared, ...road(502, 58.9, 12.0, 90)] } });
    w.run(['se-gotaland-west', 'no-ost']);
    for (const id of ['se-gotaland-west', 'no-ost']) {
        assert.deepEqual(w.records(id).map((r) => r.limit).sort(), [70, 80, 90], id);
    }
});

test('N22: a road in two versions is the newer one, tags and geometry together', { skip }, () => {
    const older = road(500, ...BORDER, 60);
    const newer = [nodeLine(5000, BORDER[0] + 0.002, BORDER[1] - 0.001, { v: 2, day: 9 }), nodeLine(5001, BORDER[0] + 0.002, BORDER[1] + 0.001, { v: 2, day: 9 }),
        wayLine(500, 'highway=primary,maxspeed=80', [5000, 5001], { v: 2, day: 9 })];
    for (const [se, no] of [[older, newer], [newer, older]]) {
        const w = world({ se: { lines: se }, no: { lines: no } });
        w.run(['se-gotaland-west']);
        const [only, ...rest] = w.records('se-gotaland-west');
        assert.equal(rest.length, 0);
        assert.equal(only.limit, 80);
        assert.deepEqual([...new Set(only.nodes.map(([lat]) => lat.toFixed(4)))], [(BORDER[0] + 0.002).toFixed(4)]);
    }
});

test('N22: the pack\'s data date is that of its oldest extract', { skip }, () => {
    const w = world({ se: { lines: road(500, ...BORDER, 70), day: 20 }, dk: { day: 18 }, no: { day: 19 } });
    w.run(['se-gotaland-west']);
    assert.equal(JSON.parse(w.part('se-gotaland-west', 'pack.json')).dataDate, 20261218);
});

test('N22: a second extract refused: the region is held back and names it, the others are published', { skip }, () => {
    const w = world({ se: { lines: road(500, ...BORDER, 70) }, dk: null });
    const e = w.extract(['se-gotaland-west', 'se-svealand-east']);
    assert.equal(e.status, 1, e.stdout + e.stderr);
    assert.match(e.stderr, /se-gotaland-west: download: could not download denmark-latest\.osm\.pbf/);
    const b = w.make(['se-gotaland-west', 'se-svealand-east']);
    assert.equal(b.status, 1, b.stdout + b.stderr);
    assert.deepEqual(fs.readdirSync(w.dist).filter((f) => f.endsWith('.zip')), ['se-svealand-east.zip']);
    assert.match(b.stdout + b.stderr, /se-gotaland-west[\s\S]*denmark-latest\.osm\.pbf/);
});

test('N22: a run of one Danish part alone fetches all three extracts and builds one region', { skip }, () => {
    for (const id of ['dk-west', 'dk-east']) {
        const w = world({ dk: { lines: road(500, 55.6867, 12.5701, 60) } });
        w.run([id]);
        assert.deepEqual(['dk', 'no', 'se', 'nl', 'au'].map(w.cached), [true, true, true, false, false], id);
        assert.deepEqual(fs.readdirSync(w.dist).filter((f) => f.endsWith('.zip')), [`${id}.zip`]);
    }
});

test('N22: on GitHub an extract stays until the last region that reads it, also as a second one, is cut', { skip }, () => {
    const w = world({ se: { lines: road(500, ...BORDER, 70) } });
    const e = w.extract(['se-skane', 'se-gotaland-west', 'se-gotaland-east'], { GITHUB_ACTIONS: 'true' });
    assert.equal(e.status, 0, e.stdout + e.stderr);
    assert.deepEqual(['se', 'dk', 'no'].map(w.cached), [false, false, false]);
    // each was fetched once: had one been deleted early, it would have been downloaded again
    for (const f of ['sweden', 'denmark', 'norway']) assert.equal(e.stderr.split(`Downloading ${f}-latest`).length - 1, 1, f);
});

test('N22: a Norwegian camera in the box of a SE part and a German one in a DK part are not in the pack; Danish and Swedish ones are', { skip }, () => {
    const at = { norway: [59.3, 11.2], swedish: [57.7072, 11.9668], danish: [55.6867, 12.5701], german: [54.65, 9.0], swedishByDk: [55.6053, 13.0002], danishByGw: [57.44, 10.54] };
    const w = world({
        se: { lines: [camera(1, ...at.swedish), camera(2, ...at.swedishByDk)] },
        no: { lines: [camera(3, ...at.norway)] },
        dk: { lines: [camera(4, ...at.danish), camera(5, ...at.german), camera(6, ...at.danishByGw)] },
    });
    w.run(['se-gotaland-west', 'dk-west', 'dk-east', 'no-ost']);
    const names = (id) => w.cameras(id).map((c) => Object.keys(at).find((k) => at[k].join(',') === c)).sort();
    assert.deepEqual(names('se-gotaland-west'), ['danishByGw', 'swedish']);
    assert.deepEqual(names('dk-west'), ['danishByGw']);
    assert.deepEqual(names('dk-east'), ['danish', 'swedishByDk']);
    assert.deepEqual(names('no-ost'), []);
});

/* The regions that read one extract are built as at d70d7f80, the commit before N22. */

const BEFORE = 'd70d7f80';
const git = (...args) => spawnSync('git', ['-C', root, ...args], { maxBuffer: 1 << 28 });
// ae came later (N27)
const SINGLE = CFG.regions.filter((r) => !['DK', 'NO', 'SE', 'AE'].includes(r.countryCode)).map((r) => r.id);

test('N22: the regions of one extract give the same bytes as before', { skip: skip || (git('cat-file', '-e', `${BEFORE}^{commit}`).status !== 0 && `${BEFORE} is not in this repository`) }, () => {
    const data = {};
    SINGLE.forEach((id, i) => {
        const r = region(id);
        const [lat, lon] = [r.landmarks[0].lat, r.landmarks[0].lon];
        (data[r.extract] ||= { lines: [] }).lines.push(...road(100 + i, lat, lon, 60), camera(9000 + i, lat + 0.001, lon));
    });
    const old = setup();
    for (const f of ['tools/maps/fetch-extract.sh', 'tools/maps/build-pack.mjs', 'tools/maps/camera-rules.mjs', 'tools/maps/outline.mjs', 'tools/maps/regions.json']) {
        fs.writeFileSync(path.join(old.repo, f), git('show', `${BEFORE}:${f}`).stdout);
    }
    const file = path.join(old.repo, 'tools/maps/regions.json');
    fs.writeFileSync(file, fs.readFileSync(file, 'utf8').replace(/"landmarks": \[[^\]]*\]/, '"landmarks": [{ "name": "the middle", "lat": 1.35, "lon": 103.75 }]'));
    const [then, now] = [world(data, old), world(data)];
    for (const w of [then, now]) w.run(SINGLE);
    for (const id of SINGLE) {
        for (const name of ['limits.bin', 'cameras.bin', 'mapbg.bin', 'pack.json']) assert.ok(then.part(id, name).equals(now.part(id, name)), `${id} ${name}`);
    }
});

/* N23 and N24 */

const ring = (s, w, n, e) => [[s, w], [s, e], [n, e], [n, w], [s, w]];
function borders(code, rings) {
    let id = 3000;
    const ways = rings.flatMap((r) => r.slice(1).map((p, i) => [r[i], p]));
    const ids = ways.map(() => id++);
    return [...ways.map((pts, i) => way(ids[i], 'boundary=administrative', pts)),
        `r50 v1 Tboundary=administrative,ISO3166-1=${code} M${ids.map((i) => `w${i}@outer`).join(',')}`].join('\n') + '\n';
}

test('N23: a stray ring in this run\'s border lets no camera in: it must be inside the kept outline too', { skip }, () => {
    const stray = [54.65, 9.0];
    const aarhus = [56.1496, 10.2134];
    const w = world({ dk: { lines: [camera(1, ...aarhus), camera(2, ...stray)] } });
    const e = w.extract(['dk-west']);
    assert.equal(e.status, 0, e.stdout + e.stderr);
    // the kept rings of Denmark as this run's relation, and a small square around the German camera
    const kept = JSON.parse(fs.readFileSync(path.join(root, 'tools/maps/outlines/dk.json'), 'utf8')).rings;
    w.put('tools/maps/.cache/osm-dk-west/countries.opl', borders('DK', [...kept, ring(54.63, 8.95, 54.7, 9.05)]));
    const b = w.make(['dk-west']);
    assert.equal(b.status, 0, b.stdout + b.stderr);
    assert.doesNotMatch(b.stdout, /WARNING dk-west: a fallback/);
    assert.deepEqual(w.cameras('dk-west'), [aarhus.join(',')]);
});

test('N24: the Danish maps draw no border lines', { skip }, () => {
    for (const id of ['dk-west', 'dk-east']) {
        assert.equal(region(id).borderLines, false, id);
        const w = world({ dk: { lines: road(500, 55.6867, 12.5701, 60) } });
        assert.equal(w.extract([id]).status, 0);
        assert.equal(w.make([id]).status, 0);
        const bare = w.part(id, 'mapbg.bin');
        const [lat, lon] = [region(id).fineBox[0] + 0.1, region(id).fineBox[1] + 0.1];
        w.put(`tools/maps/.cache/osm-${id}/boundary.opl`, way(1, 'boundary=administrative', [[lat, lon], [lat + 0.2, lon]]) + '\n');
        assert.equal(w.make([id]).status, 0);
        assert.ok(w.part(id, 'mapbg.bin').equals(bare), id);
    }
});
