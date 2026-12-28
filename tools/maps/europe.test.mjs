// Europe A (more-regions N17) and the kept country outlines (N18): one test per row of N18.6, through the real scripts on
// made-up data. Run: node --test tools/maps/europe.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { spawnSync, execFileSync } from 'node:child_process';
import { root, tmp, setup, node, way, MY_BOX } from './test-fixtures.mjs';
import { areaKm2, containsPoint, KEPT_CODES } from './outline.mjs';
import { eachRecord } from './compare.mjs';
import { decode } from '../speed-cameras/cameras.mjs';

const REGIONS = JSON.parse(fs.readFileSync(path.join(root, 'tools/maps/regions.json'), 'utf8')).regions;
const EUROPE = ['nl-north', 'nl-overijssel', 'nl-gelderland', 'nl-north-holland', 'nl-south-holland', 'nl-south', 'dk-west', 'dk-east', 'no-vest', 'no-ost', 'no-north', 'se-skane', 'se-gotaland-west', 'se-gotaland-east', 'se-svealand-east', 'se-svealand-west', 'se-norrland'];

const ringOf = ([s, w, n, e]) => [[s, w], [s, e], [n, e], [n, w], [s, w]];
const sides = (ring) => ring.slice(1).map((p, i) => [ring[i], p]);
/** countries.opl of { code: [border ways] }. */
function borders(countries) {
    let id = 3000;
    return Object.entries(countries).map(([code, ways], c) => {
        const ids = ways.map(() => id++);
        return [...ways.map((pts, i) => way(ids[i], 'boundary=administrative', pts)),
            `r${50 + c} v1 Tboundary=administrative,ISO3166-1=${code} M${ids.map((i) => `w${i}@outer`).join(',')}`].join('\n');
    }).join('\n') + '\n';
}
const boxes = (...list) => list.flatMap((b) => sides(ringOf(b)));
const keptFile = (rings, control) => JSON.stringify({ date: '2026-12-23', areaKm2: rings.reduce((n, r) => n + areaKm2([r]), 0), control, rings });
const cam = (id, lat, lon) => node(id, lat, lon, 'highway=speed_camera');
const road = (id, tags, lat, lon) => way(id, tags, [[lat, lon - 0.001], [lat, lon + 0.001]]);

function world() {
    const s = setup();
    const report = path.join(s.repo, 'report.jsonl');
    const run = (ids, args = []) => {
        fs.rmSync(report, { force: true });
        const r = spawnSync(process.execPath, [path.join(s.repo, 'tools/maps/build-pack.mjs'), '--out', s.dist, ...args, ...ids],
            { encoding: 'utf8', env: { ...process.env, MAPS_REPORT: report, GITHUB_STEP_SUMMARY: '', GITHUB_ACTIONS: '' } });
        const issue = fs.existsSync(report) ? fs.readFileSync(report, 'utf8') : '';
        return { ...r, issue, said: r.stdout + r.stderr };
    };
    /** The camera rules' last gate over the finished packs. */
    const gate = (...ids) => spawnSync(process.execPath, [path.join(s.repo, 'tools/maps/camera-rules.mjs'), 'check', s.dist, ...ids], { encoding: 'utf8' });
    const extract = (id, { sel, countries, coast = '' }) => {
        const dir = `tools/maps/.cache/osm-${id}/`;
        s.put(dir + 'osm-date.txt', '2026-12-20T00:00:00Z\n');
        s.put(dir + 'sel.opl', sel.join('\n') + '\n');
        s.put(dir + 'countries.opl', countries);
        s.put(dir + 'coast.opl', coast);
        s.put(dir + 'boundary.opl', '');
    };
    const part = (id, name) => execFileSync('unzip', ['-p', path.join(s.dist, `${id}.zip`), name], { maxBuffer: 1 << 28 });
    const cameras = (id) => decode(part(id, 'cameras.bin')).records.map((c) => `${c.lat},${c.lon}`).sort();
    const limits = (id) => {
        const out = [];
        eachRecord(part(id, 'limits.bin'), (limit, my, nodes) => out.push([nodes[0][0] / 1e6, limit]));
        return out.sort((a, b) => a[0] - b[0]).map(([, limit]) => limit);
    };
    const config = (change) => {
        const file = path.join(s.repo, 'tools/maps/regions.json');
        const cfg = JSON.parse(fs.readFileSync(file, 'utf8'));
        change(cfg, (id) => cfg.regions.find((r) => r.id === id));
        fs.writeFileSync(file, JSON.stringify(cfg));
    };
    return { ...s, run, gate, extract, part, cameras, limits, config };
}

/* Peninsular Malaysia: the square of the other tests, its kept outline, and a camera in Thailand north of it. */

const MY_RING = ringOf(MY_BOX);
const [SOUTH, EAST, NORTH, WEST] = sides(MY_RING);
const CONTROL = [['Kuala Lumpur', 3.15, 101.7, true], ['Taiping', 4.85, 100.74, true], ['Kuantan', 3.8, 103.3, true], ['Johor', 1.5, 103.7, true],
    ['Sadao', 6.5, 101.25, false], ['Hat Yai', 6.3, 100.4, false], ['Songkhla', 6.6, 100.6, false], ['Narathiwat', 6.4, 101.8, false]];
const THAI = '6.5,101.25';
const MY_CAMERAS = ['1.35,103.75', '1.36,103.75', '1.37,103.76', '1.45,103.75'];
const shortened = (gap) => [[SOUTH[0], [SOUTH[1][0], SOUTH[1][1] - gap]], EAST, NORTH, WEST];
// the right square but for a finger into Thailand: under 1% more area, only the control point there tells
const [S0, W0, N0, E0] = MY_BOX;
const WRONG = sides([[S0, W0], [S0, E0], [N0, E0], [N0, 101.4], [6.6, 101.4], [6.6, 101.1], [N0, 101.1], [N0, W0], [S0, W0]]);

function malaysia(ways, kept = keptFile([MY_RING], CONTROL)) {
    const w = world();
    const sel = path.join(w.repo, 'tools/maps/.cache/osm-my-peninsular/sel.opl');
    fs.appendFileSync(sel, cam(10, 6.5, 101.25) + '\n');
    w.put('tools/maps/.cache/osm-my-peninsular/countries.opl', ways ? borders({ MY: ways }) : '');
    if (kept !== null) w.put('tools/maps/outlines/my.json', kept);
    else fs.rmSync(path.join(w.repo, 'tools/maps/outlines/my.json'));
    return w;
}

function published(w, r, step) {
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('my-peninsular'), MY_CAMERAS);
    assert.ok(!r.said.includes(THAI) && !r.issue.includes('101.25'), r.said);
    assert.equal(w.gate('my-peninsular').status, 0);
    if (step === 1) {
        assert.doesNotMatch(r.said, /outline of MY|my\.json|WARNING my-peninsular/);
        assert.doesNotMatch(r.issue, /"border"/);
    } else {
        assert.match(r.said, new RegExp(`WARNING my-peninsular: a fallback outline of MY was used \\(step ${step}\\)`));
        assert.match(r.issue, /"border":true/);
    }
}

test('N18: MY border whole: step 1, no warning, the same cameras as without a kept outline', () => {
    const w = malaysia(sides(MY_RING));
    published(w, w.run(['my-peninsular']), 1);
});

test('N18: one MY piece missing, gap 300 m: step 2, warning, published', () => {
    const w = malaysia(shortened(0.0027));
    published(w, w.run(['my-peninsular']), 2);
});

test('N18: a long MY piece missing: step 3, warning, published, no Thai camera', () => {
    const w = malaysia(shortened(0.5));
    published(w, w.run(['my-peninsular']), 3);
});

test('N18: MY relation absent: step 3, warning, published, no Thai camera', () => {
    const w = malaysia(null);
    published(w, w.run(['my-peninsular']), 3);
});

test('N18: border closed but wrong (Thai town inside): step 3', () => {
    const w = malaysia(WRONG);
    const r = w.run(['my-peninsular']);
    published(w, r, 3);
    assert.match(r.said, /only 7 of 8 control points/);
});

test('N18: a border that leaves out a landmark: step 3, though area and control points agree', () => {
    // a notch around Ipoh
    const notch = sides([[S0, W0], [S0, E0], [N0, E0], [N0, W0], [4.65, W0], [4.65, 101.15], [4.55, 101.15], [4.55, W0], [S0, W0]]);
    const w = malaysia(notch);
    const r = w.run(['my-peninsular']);
    published(w, r, 3);
    assert.match(r.said, /does not hold Ipoh/);
});

for (const [what, kept, why] of [['missing', null, 'it is missing'], ['damaged', '{"rings":', 'it is damaged']]) {
    test(`N18: kept file ${what}, OSM good: published with a warning that names the file`, () => {
        const w = malaysia(sides(MY_RING), kept);
        const r = w.run(['my-peninsular']);
        assert.equal(r.status, 0, r.said);
        assert.deepEqual(w.cameras('my-peninsular'), MY_CAMERAS);
        assert.match(r.said, new RegExp(`WARNING my-peninsular: outlines/my\\.json cannot be used \\(${why}\\)`));
        assert.match(r.issue, /outlines\/my\.json/);
    });
}

test('N18: kept file missing and OSM broken: held back, with reason and what to do', () => {
    for (const ways of [shortened(0.5), null]) {
        const w = malaysia(ways, null);
        const r = w.run(['my-peninsular']);
        assert.equal(r.status, 1, r.said);
        assert.match(r.stderr, /^my-peninsular: country border: the outline of MY is missing or does not close, and outlines\/my\.json cannot be used/m);
        assert.match(r.stderr, /What to do first: Check the border/);
        assert.ok(!fs.existsSync(path.join(w.dist, 'my-peninsular.zip')));
    }
});

test('N18: the warning about a country border is in the issue, and the next clean run closes it', () => {
    const w = malaysia(null);
    const r = w.run(['my-peninsular']);
    const bin = tmp();
    const body = path.join(bin, 'body');
    fs.writeFileSync(path.join(bin, 'gh'), `#!/usr/bin/env bash
case "$1 $2" in "issue create") while [ "$1" != --title ]; do shift; done; echo "$2" > "${body}"; while [ "$1" != --body-file ]; do shift; done; cat "$2" >> "${body}" ;; esac
`, { mode: 0o755 });
    const issue = spawnSync(process.execPath, [path.join(w.repo, 'tools/maps/issue.mjs')], {
        encoding: 'utf8',
        env: { ...process.env, PATH: `${bin}:${process.env.PATH}`, RESULT: 'success', REGIONS: 'my-peninsular', REPORT: r.issue, RUN_URL: 'u', GITHUB_REPOSITORY: 'o/m', GITHUB_REPOSITORY_OWNER: 'o' },
    });
    assert.equal(issue.status, 0, issue.stdout + issue.stderr);
    const text = fs.readFileSync(body, 'utf8');
    assert.match(text, /^Map build warning: country border check for my-peninsular$/m);
    assert.match(text, /a fallback outline of MY was used \(step 3\)/);
    assert.match(text, /"border":\["my-peninsular"\]/);
    assert.doesNotMatch(text, /Singapore border|536780/);
});

/* The Netherlands: Belgium is a neighbour the extract holds in part only; Germany is not allowed. */

const NL = [50.7, 3.2, 53.7, 6.9];
const BE = [49.5, 2.5, 50.7, 6.9];
const DE = [49.0, 6.9, 54.0, 9.0];
const NL_CONTROL = [['Eindhoven', 51.44, 5.48, true], ['Utrecht', 52.09, 5.12, true], ['Antwerp', 50.6, 4.4, false], ['Kleve', 51.79, 7.0, false]];
const BE_CONTROL = [['Liege', 50.63, 5.57, true], ['Brussels', 50.2, 4.35, true], ['Eindhoven', 51.44, 5.48, false], ['Aachen', 50.6, 7.0, false]];

function netherlands() {
    const w = world();
    w.put('tools/maps/outlines/nl.json', keptFile([ringOf(NL)], NL_CONTROL));
    w.put('tools/maps/outlines/be.json', keptFile([ringOf(BE)], BE_CONTROL));
    w.extract('nl-south', {
        sel: [cam(1, 51.44, 5.48), cam(2, 50.67, 4.5), cam(3, 51.3, 7.0), road(10, 'highway=primary,maxspeed=80', 51.5, 5.0)],
        countries: borders({ NL: boxes(NL), BE: boxes(BE).slice(1), DE: boxes(DE) }),
    });
    return w;
}

test('N18: BE not whole in the NL extract: its kept outline, a line in the log only; a German camera is not in the pack', () => {
    const w = netherlands();
    const r = w.run(['nl-south']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('nl-south'), ['50.67,4.5', '51.44,5.48']);
    assert.match(r.stdout, /a fallback outline of BE was used \(step 3\)/);
    assert.doesNotMatch(r.stdout, /WARNING nl-south/);
    assert.doesNotMatch(r.issue, /"border"|"list"|BE/);
    assert.doesNotMatch(r.said, /51\.30*,7/);
    assert.equal(w.gate('nl-south').status, 0);
});

test('N18: parts overseas are left out of the outline before the check', () => {
    const w = netherlands();
    // Bonaire: a tenth of the fixture's area again would fail the 5% area check if it stayed
    w.put('tools/maps/.cache/osm-nl-south/countries.opl', borders({ NL: boxes(NL, [12.0, -68.4, 13.0, -67.4]), BE: boxes(BE) }));
    const r = w.run(['nl-south']);
    assert.equal(r.status, 0, r.said);
    assert.doesNotMatch(r.said, /fallback outline of NL/);
});

/* Denmark and Sweden. */

const DK = [[54.5, 8.0, 57.8, 12.7], [54.9, 14.6, 55.4, 15.2]];
const SE = [55.2, 12.8, 69.1, 24.0];

test('N18: a German camera is not in the DK pack; a Swedish one in its box is, when the extract holds it', () => {
    const w = world();
    w.put('tools/maps/outlines/dk.json', keptFile(DK.map(ringOf), [['Odense', 55.4, 10.39, true], ['Malmo', 55.6, 13.0, false]]));
    w.put('tools/maps/outlines/se.json', keptFile([ringOf(SE)], [['Malmo', 55.6, 13.0, true], ['Odense', 55.4, 10.39, false]]));
    w.extract('dk-east', {
        sel: [cam(1, 55.68, 12.57), cam(2, 55.6, 13.0), cam(3, 54.48, 11.0), road(10, 'highway=primary,maxspeed=80', 55.5, 10.0)],
        countries: borders({ DK: boxes(...DK), SE: boxes(SE), DE: boxes([53.0, 8.0, 54.5, 12.0]) }),
    });
    const r = w.run(['dk-east']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('dk-east'), ['55.6,13', '55.68,12.57']);
    assert.doesNotMatch(r.said, /54\.48/);
});

test('N18: a Finnish camera in the box of a SE part is not in the pack', () => {
    const w = world();
    w.put('tools/maps/outlines/se.json', keptFile([ringOf(SE)], [['Lulea', 65.58, 22.15, true], ['Oulu', 65.0, 25.5, false]]));
    w.extract('se-norrland', {
        sel: [cam(1, 65.58, 22.15), cam(2, 65.8, 24.2), road(10, 'highway=primary,maxspeed=80', 64.0, 20.0)],
        // a SE as far as the part's landmarks go
        countries: borders({ SE: boxes(SE), FI: boxes([60.0, 24.0, 70.0, 30.0]) }),
    });
    w.config((cfg, region) => { region('se-norrland').landmarks = [{ name: 'Lulea', lat: 65.5848, lon: 22.1547 }]; });
    const r = w.run(['se-norrland']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('se-norrland'), ['65.58,22.15']);
});

test('N18: a NO part: no camera, format 3, no position in any file or log', () => {
    const w = world();
    w.extract('no-ost', {
        sel: [cam(1, 59.9271, 10.7213), road(10, 'highway=primary,maxspeed=80', 60.0, 11.0)],
        countries: '',
    });
    const r = w.run(['no-ost']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('no-ost'), []);
    assert.equal(w.entry('no-ost').camerasFormat, 3);
    assert.equal(w.entry('no-ost').cameraCount, 0);
    const files = [r.said, r.issue, fs.readFileSync(path.join(w.dist, 'manifest.json'), 'utf8'), w.part('no-ost', 'pack.json').toString(),
        zlib.gunzipSync(fs.readFileSync(path.join(w.dist, 'last-good-sources.json.gz'))).toString()];
    for (const text of files) assert.doesNotMatch(text, /59\.927|10\.721/);
});

/* N17. */

test('N17.2: a pack over the zipped or the unzipped size is held back and says so; the others are published', () => {
    for (const [limit, pattern] of [
        [(cfg, size) => { cfg.sizeLimit.maxDownloadBytes = size.sg.downloadBytes - 1; }, /^sg: pack size: the pack is too large, [\d.]+ MB zipped .*the region has to be split/m],
        [(cfg, size) => { cfg.sizeLimit.referenceInstalledBytes = Math.floor((size.sg.installedBytes - 1) / 1.25); },
            /^sg: pack size: the pack is too large, [\d.]+ MB unzipped \(at most 1\.25 times the [\d.]+ MB of au-nsw\)/m],
    ]) {
        const w = world();
        assert.equal(w.run(['sg', 'my-east']).status, 0);
        const size = { sg: w.entry('sg'), east: w.entry('my-east') };
        assert.ok(size.east.installedBytes < size.sg.installedBytes - 1 && size.east.downloadBytes < size.sg.downloadBytes - 1);
        w.config((cfg) => limit(cfg, size));
        const r = w.run(['sg', 'my-east']);
        assert.equal(r.status, 1, r.said);
        assert.match(r.stderr, pattern);
        assert.match(r.stderr, /What to do first: A restart does not help/);
        assert.deepEqual(w.json('held.json').held.map((h) => h.id), ['sg']);
        assert.ok(!fs.existsSync(path.join(w.dist, 'sg.zip')));
        assert.ok(fs.existsSync(path.join(w.dist, 'my-east.zip')));
    }
});

test('N17.2: the unzipped size is compared with the published au-nsw where there is one', () => {
    const w = world();
    const reference = path.join(w.repo, 'published');
    fs.mkdirSync(reference);
    fs.writeFileSync(path.join(reference, 'manifest.json'), JSON.stringify({ packs: [{ id: 'au-nsw', installedBytes: 100 }] }));
    const r = w.run(['sg'], ['--reference', reference, '--accept', 'sg']);
    assert.equal(r.status, 1, r.said);
    assert.match(r.stderr, /at most 1\.25 times the 0\.00 MB of au-nsw/);
});

test('N17.2: the committed limits: 14 MB zipped, 1.25 times au-nsw unzipped', () => {
    const { sizeLimit } = JSON.parse(fs.readFileSync(path.join(root, 'tools/maps/regions.json'), 'utf8'));
    assert.deepEqual(sizeLimit, { maxDownloadBytes: 14 * 1048576, installedFactor: 1.25, reference: 'au-nsw', referenceInstalledBytes: 17274366 });
});

/** Ragged islands inside the box of no-ost: a coast that 300 m lines cannot make small. */
function islands() {
    const out = [];
    for (let i = 0; i < 60; i++) {
        const [lat, lon, r] = [58.2 + (i % 10) * 0.35, 9 + Math.floor(i / 10) * 0.55, 0.004 + (i % 7) * 0.012];
        const pts = [];
        for (let a = 0; a < 80; a++) {
            const k = r * (a % 2 ? 1 : 0.6);
            pts.push([lat + k * Math.sin((a / 80) * 2 * Math.PI), lon + 2 * k * Math.cos((a / 80) * 2 * Math.PI)]);
        }
        out.push(way(100 + i, 'natural=coastline', [...pts, pts[0]]));
    }
    return out.join('\n') + '\n';
}

test('N17.3: a coast is drawn coarser until mapbg.bin fits the cap, else the region is held back', () => {
    const w = world();
    w.extract('no-ost', { sel: [road(10, 'highway=primary,maxspeed=80', 60.0, 11.0)], countries: '', coast: islands() });
    const size = (cap) => {
        w.config((cfg, region) => { region('no-ost').mapbgMaxBytes = cap; });
        const r = w.run(['no-ost']);
        return r.status ? r : w.part('no-ost', 'mapbg.bin').length;
    };
    const free = size(10000000);
    assert.ok(free > 3000, `${free}`);
    const capped = size(Math.floor(free / 2));
    assert.ok(capped <= free / 2, `${capped} of ${free}`);
    const held = size(10);
    assert.equal(held.status, 1);
    assert.match(held.stderr, /^no-ost: pack size: mapbg\.bin is \d+ bytes with the coarsest lines \(at most 10\)/m);
});

test('N17.4: urban codes mean 50; other codes, none and variable have no limit; a conditional limit changes nothing', () => {
    const w = netherlands();
    const values = ['NL:urban', 'DK:urban', 'NO:urban', 'SE:urban', 'NL:rural', 'DE:urban', 'none', 'variable',
        '100,maxspeed:conditional=40%20%%40%%20%(Mo-Fr%20%07:00-09:00),hazard=school_zone,school_zone=yes'];
    w.put('tools/maps/.cache/osm-nl-south/sel.opl',
        values.map((v, i) => road(10 + i, `highway=motorway,maxspeed=${v}`, 51.0 + i * 0.05, 5.0)).join('\n') + '\n');
    const r = w.run(['nl-south']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.limits('nl-south'), [50, 50, 50, 50, 0, 0, 0, 0, 100]);
});

test('N17.5 and the places: the regions of NL, DK, NO and SE, their countries, boxes, must-have roads and landmarks', () => {
    const want = { NL: ['BE', 'DE'], DK: ['DE', 'SE'], NO: ['SE', 'FI', 'RU'], SE: ['NO', 'FI', 'DK'] };
    const inside = ([s, w, n, e], lat, lon) => lat >= s && lat <= n && lon >= w && lon <= e;
    for (const id of EUROPE) {
        const r = REGIONS.find((x) => x.id === id);
        assert.ok(r, id);
        assert.equal(r.countryCode, id.slice(0, 2).toUpperCase(), id);
        assert.deepEqual(r.neighbours, want[r.countryCode], id);
        assert.equal(r.defaultLimit50, false);
        assert.ok(r.mustHave.length >= 3, id);
        assert.ok(r.landmarks.length >= 5 && r.landmarks.length <= 7, id);
        for (const m of r.mustHave) assert.ok(inside(r.coreBounds, ...m.at), `${id} ${m.name}`);
        for (const l of r.landmarks) assert.ok(inside(r.coreBounds, l.lat, l.lon), `${id} ${l.name}`);
        const [s, w, n, e] = r.coreBounds;
        assert.ok(r.bounds[0] < s && r.bounds[1] < w && r.bounds[2] > n && r.bounds[3] > e, id);
        assert.equal(r.mapbgMaxBytes, ['NO', 'SE'].includes(r.countryCode) ? 83169 : undefined, id);
    }
});

test('N19: every province of the Netherlands, region of Denmark and county of Norway and Sweden is in exactly one part; no id or name is used twice', () => {
    // without the Caribbean Netherlands, Svalbard and Jan Mayen
    const units = {
        NL: 'DR FL FR GE GR LI NB NH OV UT ZE ZH',
        DK: '81 82 83 84 85',
        NO: '03 11 15 18 31 32 33 34 39 40 42 46 50 55 56',
        SE: 'AB AC BD C D E F G H I K M N O S T U W X Y Z',
    };
    for (const [code, list] of Object.entries(units)) {
        const parts = REGIONS.filter((r) => r.countryCode === code);
        assert.ok(parts.every((r) => r.isoTag === 'ISO3166-2'), code);
        assert.deepEqual(parts.flatMap((r) => r.iso).sort(), list.split(' ').map((u) => `${code}-${u}`).sort());
        assert.ok(parts.length <= (code === 'NO' ? 5 : 6), code);
    }
    for (const key of ['id', 'name']) assert.equal(new Set(REGIONS.map((r) => r[key])).size, REGIONS.length, key);
});

test('the committed kept outlines: closed, area and control points agree, and they hold their regions\' landmarks and roads', () => {
    for (const code of KEPT_CODES) {
        const kept = JSON.parse(fs.readFileSync(path.join(root, `tools/maps/outlines/${code.toLowerCase()}.json`), 'utf8'));
        assert.match(kept.date, /^\d{4}-\d\d-\d\d/);
        assert.ok(kept.rings.every((r) => r.length >= 4 && String(r[0]) === String(r[r.length - 1])), code);
        assert.ok(Math.abs(kept.rings.reduce((n, r) => n + areaKm2([r]), 0) - kept.areaKm2) < 0.01 * kept.areaKm2, code);
        assert.ok(kept.control.some((c) => c[3]) && kept.control.some((c) => !c[3]), code);
        for (const [name, lat, lon, is] of kept.control) assert.equal(containsPoint(kept.rings, lat, lon), is, `${code} ${name}`);
        for (const r of REGIONS.filter((x) => x.countryCode === code)) {
            for (const l of r.landmarks) assert.ok(containsPoint(kept.rings, l.lat, l.lon), `${r.id} ${l.name}`);
        }
    }
});

test('the sync carries every kept outline', () => {
    const sh = fs.readFileSync(path.join(root, 'tools/maps/publish-maps.sh'), 'utf8');
    for (const code of ['sg', ...KEPT_CODES.map((c) => c.toLowerCase())]) assert.match(sh, new RegExp(`for f in .* outlines/${code}\\.json `));
});

test('N18: the command writes a kept outline from a closed relation, and only if its control points agree', () => {
    const w = world();
    const file = 'tools/maps/outlines/my.json';
    const keep = () => spawnSync(process.execPath, [path.join(w.repo, 'tools/maps/outline.mjs'), '--keep', 'MY',
        path.join(w.repo, 'tools/maps/.cache/osm-my-peninsular/countries.opl'), '2026-12-23'], { encoding: 'utf8' });
    const read = () => fs.readFileSync(path.join(w.repo, file), 'utf8');
    w.put(file, JSON.stringify({ control: CONTROL }));
    w.put('tools/maps/.cache/osm-my-peninsular/countries.opl', '');
    assert.equal(keep().status, 1);
    w.put('tools/maps/.cache/osm-my-peninsular/countries.opl', borders({ MY: sides(MY_RING) }));
    const r = keep();
    assert.equal(r.status, 0, r.stderr);
    const written = read();
    assert.ok(Math.abs(JSON.parse(written).areaKm2 - areaKm2([MY_RING])) < 1);
    for (const ways of [shortened(0.5), WRONG]) {
        w.put('tools/maps/.cache/osm-my-peninsular/countries.opl', borders({ MY: ways }));
        assert.equal(keep().status, 1);
        assert.equal(read(), written);
    }
    // a build never writes it
    w.put('tools/maps/.cache/osm-my-peninsular/countries.opl', '');
    assert.equal(w.run(['my-peninsular']).status, 0);
    assert.equal(read(), written);
});

test('N17.6: on GitHub an extract is deleted once its last region of the run is cut; elsewhere it stays', () => {
    const w = world();
    const bin = tmp();
    const log = path.join(bin, 'log');
    const script = (name, body) => fs.writeFileSync(path.join(bin, name), '#!/usr/bin/env bash\n' + body, { mode: 0o755 });
    fs.writeFileSync(path.join(bin, 'pbf'), 'pbf');
    script('curl', `
out=''; url=''
while [ $# -gt 0 ]; do case "$1" in -o) out="$2"; shift 2 ;; http*) url="$1"; shift ;; *) shift ;; esac; done
case "$url" in *.md5) echo "$(md5sum "${bin}/pbf" | cut -d' ' -f1)  f" > "$out" ;; *) echo "get \${url##*/}" >> "${log}"; cp "${bin}/pbf" "$out" ;; esac
`);
    // says which extracts are on the disk when a region is begun
    script('osmium', `
if [ "$1" = fileinfo ]; then echo "$(basename "\${@: -1}"): $(cd "$(dirname "\${@: -1}")" && echo *.pbf)" >> "${log}"; echo 2026-12-20T00:00:00Z; exit; fi
for ((i = 1; i <= $#; i++)); do if [ "\${!i}" = -o ]; then j=$((i + 1)); : > "\${!j}"; fi; done
`);
    const cache = path.join(w.repo, 'tools/maps/.cache');
    const run = (GITHUB_ACTIONS) => {
        fs.rmSync(log, { force: true });
        const r = spawnSync('bash', [path.join(w.repo, 'tools/maps/fetch-extract.sh'), 'sg', 'my-east', 'nz'],
            { encoding: 'utf8', env: { ...process.env, PATH: `${bin}:${process.env.PATH}`, GITHUB_ACTIONS } });
        assert.equal(r.status, 0, r.stdout + r.stderr);
        return { said: fs.readFileSync(log, 'utf8').trim().split('\n'), left: fs.readdirSync(cache).filter((f) => /\.pbf(\.md5)?$/.test(f)).sort() };
    };
    const my = 'malaysia-singapore-brunei-latest.osm.pbf';
    const nz = 'new-zealand-latest.osm.pbf';
    assert.deepEqual(run('true'), { said: [`get ${my}`, `${my}: ${my}`, `${my}: ${my}`, `get ${nz}`, `${nz}: ${nz}`], left: [] });
    assert.deepEqual(run('').left, [my, `${my}.md5`, nz, `${nz}.md5`]);
});
