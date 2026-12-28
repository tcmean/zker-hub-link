// The camera rules by country (DECISIONS N5 to N7 of more-regions): what may be in a pack, in the lists kept for the next build,
// and in what a run says. Run: node --test tools/maps/camera-rules.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { spawnSync, execFileSync } from 'node:child_process';
import { root, tmp, setup, sel, node, countryBorders, MY_BOX } from './test-fixtures.mjs';
import { decode } from '../speed-cameras/cameras.mjs';

const RULES = 'tools/maps/camera-rules.json';

function world() {
    const s = setup();
    const report = path.join(s.repo, 'report.jsonl');
    const summary = path.join(s.repo, 'summary.md');
    const run = (script, args) => {
        for (const f of [report, summary]) fs.rmSync(f, { force: true });
        const r = spawnSync(process.execPath, [path.join(s.repo, script), ...args],
            { encoding: 'utf8', env: { ...process.env, MAPS_REPORT: report, GITHUB_STEP_SUMMARY: summary, GITHUB_ACTIONS: 'true' } });
        const read = (f) => (fs.existsSync(f) ? fs.readFileSync(f, 'utf8') : '');
        return { ...r, said: r.stdout + r.stderr + read(report) + read(summary), issue: read(report) };
    };
    const build = (ids, to = s.dist) => run('tools/maps/build-pack.mjs', ['--out', to, ...ids]);
    const gate = (ids, dir = s.dist) => run('tools/maps/camera-rules.mjs', ['check', dir, ...ids]);
    const rule = (code, cameras) => {
        const file = path.join(s.repo, RULES);
        const list = JSON.parse(fs.readFileSync(file, 'utf8'));
        list.countries = list.countries.filter((c) => c.code !== code);
        if (cameras) list.countries.push({ code, name: code, cameras, reason: 'test', source: 'https://example.test', checked: '2026-12-22' });
        fs.writeFileSync(file, JSON.stringify(list));
    };
    const cameras = (id, dir = s.dist) => decode(execFileSync('unzip', ['-p', path.join(dir, `${id}.zip`), 'cameras.bin'])).records
        .map((c) => `${c.lat},${c.lon}`).sort();
    const kept = (dir = s.dist) => JSON.parse(zlib.gunzipSync(fs.readFileSync(path.join(dir, 'last-good-sources.json.gz')))).lists;
    const seed = () => {
        for (const [key, l] of Object.entries(kept())) s.put(`tools/maps/last-good/${key}.json`, JSON.stringify(l));
    };
    return { ...s, build, gate, rule, cameras, kept, seed };
}

const INSIDE = '1.45,103.75';
// The fixtures' Singapore cameras: the OpenStreetMap one, the data.gov.sg camera and mobile site
const SINGAPORE = ['1.35,103.75', '1.36,103.75', '1.37,103.76'];
const WITH_SG = [...SINGAPORE, INSIDE].sort();
const THAI = node(10, 6.5, 101.25, 'highway=speed_camera');
const ON_IT = node(11, 6.0, 101.5, 'highway=speed_camera');
const BLOCKED = /6\.50*\b|101\.25|101\.50*\b/;
const peninsular = (w) => w.put('tools/maps/.cache/osm-my-peninsular/sel.opl', `${node(3, 1.45, 103.75, 'highway=speed_camera')}\n${THAI}\n${ON_IT}\n${sel}`);

test('the committed list is the decided one, and says it is not legal advice', () => {
    const list = JSON.parse(fs.readFileSync(path.join(root, RULES), 'utf8'));
    assert.match(list.note, /not legal advice/);
    const codes = (answer) => list.countries.filter((c) => c.cameras === answer).map((c) => c.code).sort().join(' ');
    assert.equal(codes('yes'), 'AE AT AU BE CZ DK ES GB HU LU MY NL NZ PT RO SE SG');
    assert.equal(codes('no'), 'CH DE FI FR GR HR IE IT LI MC NO PL SI SK TH TR');
    for (const c of list.countries) assert.ok(c.name && c.reason && (c.source.startsWith('https://') || c.code === 'TH') && /^\d{4}-\d\d-\d\d$/.test(c.checked), c.code);
});

test('own country no: no camera from any source, none stored or named; the roads stay', () => {
    const w = world();
    assert.equal(w.build(['sg']).status, 0);
    const roads = w.entry('sg').roadCount;
    w.seed();
    w.rule('SG', 'no');
    const r = w.build(['sg']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('sg'), []);
    assert.equal(w.entry('sg').cameraCount, 0);
    assert.equal(w.entry('sg').homeCameraCount, 0);
    assert.equal(w.entry('sg').roadCount, roads);
    assert.deepEqual(Object.keys(w.kept()).sort(), ['school-zones']);
    assert.doesNotMatch(r.said, /vanished|WARNING|::warning|1\.3[5-7]000|103\.7[56]/);
    assert.equal(w.gate(['sg']).status, 0);
});

test('a neighbour no: only cameras inside an allowed outline, one on the border left out, and no word of the others', () => {
    const w = world();
    peninsular(w);
    const r = w.build(['my-peninsular']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('my-peninsular'), WITH_SG);
    assert.equal(w.kept()['osm-my-peninsular'].records.length, 2);
    assert.doesNotMatch(JSON.stringify(w.kept()['osm-my-peninsular']), BLOCKED);
    assert.doesNotMatch(r.said, BLOCKED);
    const gate = w.gate(['my-peninsular']);
    assert.equal(gate.status, 0, gate.said);
});

test('a neighbour that is not in the list counts as no', () => {
    const w = world();
    w.put('tools/maps/.cache/osm-my-east/sel.opl', `${node(1, 4.5, 115, 'highway=speed_camera')}\n${node(2, 7.43, 117, 'highway=speed_camera')}\n${sel.replace(/^n1 .*\n/, '')}`);
    const r = w.build(['my-east']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('my-east'), ['4.5,115']);
});

test('an own country that is not in the list has no cameras', () => {
    const w = world();
    w.rule('MY', null);
    assert.equal(w.build(['my-east']).status, 0);
    assert.deepEqual(w.cameras('my-east'), []);
});

test('without a usable outline of the own country the region is held back', () => {
    const w = world();
    // with a kept outline these fall back to it (N18, europe.test.mjs)
    fs.rmSync(path.join(w.repo, 'tools/maps/outlines/my.json'));
    for (const opl of ['', countryBorders({ MY: [1.4, 103.6, 1.6, 103.9] })]) {
        w.put('tools/maps/.cache/osm-my-peninsular/countries.opl', opl);
        const r = w.build(['my-peninsular']);
        assert.equal(r.status, 1, r.said);
        assert.match(r.stderr, /HELD BACK my-peninsular: the outline of MY/);
    }
});

test('a missing or damaged list, or a region without its neighbours, stops the build', () => {
    for (const damage of [
        (w) => fs.rmSync(path.join(w.repo, RULES)),
        (w) => w.put(RULES, '{"countries":'),
        (w) => w.put(RULES, '{"countries":[]}'),
        (w) => w.put(RULES, '{"countries":[{"code":"SG","cameras":true}]}'),
        (w) => w.put('tools/maps/regions.json', fs.readFileSync(path.join(w.repo, 'tools/maps/regions.json'), 'utf8').replace(/"neighbours": \["MY", "ID"\],/, '')),
    ]) {
        const w = world();
        damage(w);
        for (const args of [['sg'], ['--bundle']]) {
            const r = w.build(args, path.join(w.repo, 'x'));
            assert.equal(r.status, 1, r.said);
            assert.match(r.stderr, /camera-rules\.json|countryCode and neighbours/);
        }
        assert.ok(!fs.existsSync(path.join(w.repo, 'x/sg.zip')));
    }
});

test('a country changed to no: its cameras go at the next build, and the last good list does not bring them back', () => {
    const w = world();
    peninsular(w);
    w.rule('TH', 'yes');
    w.rule('ID', 'yes');
    assert.equal(w.build(['my-peninsular']).status, 0);
    assert.equal(w.cameras('my-peninsular').length, 6, 'three of OpenStreetMap, the Singapore ones too');
    w.seed();
    w.rule('TH', 'no');
    const r = w.build(['my-peninsular']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('my-peninsular'), WITH_SG);
    assert.doesNotMatch(r.said, /vanished|the list of/);
    assert.doesNotMatch(r.said, BLOCKED);
    assert.doesNotMatch(JSON.stringify(w.kept()), BLOCKED);
});

test('a kept list of a region this run does not build is left out if it may hold a blocked camera', () => {
    const w = world();
    peninsular(w);
    w.rule('TH', 'yes');
    w.rule('ID', 'yes');
    assert.equal(w.build(['my-peninsular']).status, 0);
    w.seed();
    w.rule('TH', 'no');
    assert.equal(w.build(['sg']).status, 0);
    assert.equal(w.kept()['osm-my-peninsular'], undefined);
});

test('the last gate refuses a finished pack that breaks the list, without naming a position', () => {
    const w = world();
    peninsular(w);
    w.rule('TH', 'yes');
    w.rule('ID', 'yes');
    assert.equal(w.build(['sg', 'my-peninsular']).status, 0);
    assert.equal(w.gate(['sg', 'my-peninsular']).status, 0);
    w.rule('TH', 'no');
    let r = w.gate(['sg', 'my-peninsular']);
    assert.equal(r.status, 1, r.said);
    assert.match(r.stderr, /my-peninsular: camera rules: 2 camera\(s\) outside the allowed countries/);
    assert.match(r.issue, /"id":"my-peninsular"/);
    assert.doesNotMatch(r.said, BLOCKED);
    w.rule('SG', 'no');
    r = w.gate(['sg']);
    assert.match(r.stderr, /sg: camera rules: 3 camera\(s\) although SG allows none/);
    fs.rmSync(path.join(w.repo, 'tools/maps/.cache/osm-my-peninsular/countries.opl'));
    assert.equal(w.gate(['my-peninsular']).status, 1, 'what cannot be checked is refused');
});

test('both ways of publishing run the gate before anything is uploaded', () => {
    const sh = fs.readFileSync(path.join(root, 'tools/maps/publish-maps.sh'), 'utf8');
    assert.ok(sh.indexOf('camera-rules.mjs" check') > 0 && sh.indexOf('camera-rules.mjs" check') < sh.indexOf('# ---- dry run ----'));
    const yml = fs.readFileSync(path.join(root, 'tools/maps/build-maps.yml'), 'utf8');
    assert.ok(yml.indexOf('camera-rules.mjs check') > 0 && yml.indexOf('camera-rules.mjs check') < yml.indexOf('gh release create'));
    for (const f of ['camera-rules.mjs', 'camera-rules.json']) assert.match(sh, new RegExp(`for f in .*${f.replace('.', '\\.')} `));
    assert.match(fs.readFileSync(path.join(root, 'tools/maps/fetch-extract.sh'), 'utf8'), /ISO3166-1=\}/);
});

test('the bundled map follows the list: Singapore and Malaysia, nothing beyond them', () => {
    const w = world();
    peninsular(w);
    const out = path.join(w.repo, 'bundle');
    const r = w.build(['--bundle'], out);
    assert.equal(r.status, 0, r.said);
    const all = decode(fs.readFileSync(path.join(out, 'sg_cameras.bin'))).records;
    assert.equal(all.length, 4, 'the OpenStreetMap ones in Singapore and Malaysia, the data.gov.sg camera and site');
    assert.doesNotMatch(r.said, BLOCKED);
});

/* N8: inside the outline of any allowed country, own or neighbour. */

const NEIGHBOURS = '"neighbours": ["SG", "TH", "XX", "BN"],';
const at = (id, lat, lon) => node(id, lat, lon, 'highway=speed_camera');
/** Malaysia, Thailand north of it, an unlisted XX west, Brunei (made allowed) east; one camera in each, at sea and on lines. */
function mixed(borders = { MY: MY_BOX, TH: [6.0, 99.6, 6.7, 104.0], XX: [3.0, 99.56, 4.0, 99.6], BN: [2.0, 104.0, 3.0, 104.5] }) {
    const w = world();
    const regions = fs.readFileSync(path.join(w.repo, 'tools/maps/regions.json'), 'utf8');
    w.put('tools/maps/regions.json', regions.replace('"neighbours": ["SG", "TH", "ID"],', NEIGHBOURS));
    w.rule('BN', 'yes');
    w.put('tools/maps/.cache/osm-my-peninsular/countries.opl', countryBorders(borders));
    w.put('tools/maps/.cache/osm-my-peninsular/sel.opl', [at(3, 1.45, 103.75), at(20, 6.5, 101.25), at(21, 3.5, 99.58), at(22, 2.5, 104.2),
        at(23, 1.25, 103.5), at(24, 1.40, 101.0), at(25, 1.35, 103.8), sel.replace(/^n1 .*\n/, '')].join('\n'));
    return w;
}

test('allowed, blocked and unknown neighbours of one region; the sea and the border lines (N8)', () => {
    const w = mixed();
    const r = w.build(['my-peninsular']);
    assert.equal(r.status, 0, r.said);
    // Malaysia and Brunei, and the two data.gov.sg records in Singapore; not Thailand, XX, the sea, MY's south or SG's east line
    assert.deepEqual(w.cameras('my-peninsular'), ['1.36,103.75', '1.37,103.76', INSIDE, '2.5,104.2']);
    assert.doesNotMatch(r.said, /101\.25|99\.58|103\.50*\b|101\.0|103\.80*\b/);
    assert.deepEqual(w.kept()['osm-my-peninsular'].countries, ['MY', 'SG', 'BN']);
    assert.equal(w.gate(['my-peninsular']).status, 0);
});

test('an allowed neighbour without a usable outline: its cameras are left out, and the run says so (N8)', () => {
    const w = mixed({ MY: MY_BOX });
    const r = w.build(['my-peninsular']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('my-peninsular'), ['1.36,103.75', '1.37,103.76', INSIDE]);
    assert.match(r.stdout, /my-peninsular: no usable outline of BN: its cameras are left out/);
});

test('a pack without cameras has camerasFormat 3, one with a camera stays 2 (N9)', () => {
    const w = world();
    assert.equal(w.build(['my-east']).status, 0);
    assert.equal(w.entry('my-east').cameraCount, 1);
    assert.equal(w.entry('my-east').camerasFormat, 2);
    w.rule('MY', 'no');
    assert.equal(w.build(['my-east']).status, 0);
    assert.equal(w.entry('my-east').camerasFormat, 3);
    const pack = JSON.parse(execFileSync('unzip', ['-p', path.join(w.dist, 'my-east.zip'), 'pack.json']));
    assert.equal(pack.camerasFormat, 3);
    assert.deepEqual(w.cameras('my-east'), []);
});

/* N10. */

/** A sync of a copy of the tools into a clone without a remote: the files are written and committed, the push fails. */
function syncWorld() {
    const w = world();
    for (const f of ['LICENSE', 'tools/maps/repo-files', 'tools/maps/last-good', 'tools/maps/outlines/sg.json']) {
        fs.cpSync(path.join(root, f), path.join(w.repo, f), { recursive: true });
    }
    const git = (dir, ...args) => execFileSync('git', ['-C', dir, '-c', 'user.name=t', '-c', 'user.email=t@example.test', ...args], { stdio: 'pipe' });
    git(w.repo, 'init', '-q');
    git(w.repo, 'commit', '-qm', 'x', '--allow-empty');
    const dest = tmp();
    git(dest, 'init', '-q', '-b', 'main');
    w.put('bin/gh', '#!/bin/sh\nexit 0\n');
    fs.chmodSync(path.join(w.repo, 'bin/gh'), 0o755);
    const sync = () => spawnSync('bash', [path.join(w.repo, 'tools/maps/publish-maps.sh'), '--sync-only', '--dest', dest],
        { encoding: 'utf8', input: 'tcmean/zker-hub-link-maps\n', env: { ...process.env, PATH: `${path.join(w.repo, 'bin')}:${process.env.PATH}` } });
    const lists = () => (fs.existsSync(path.join(dest, 'tools/maps/last-good')) ? fs.readdirSync(path.join(dest, 'tools/maps/last-good')).sort() : []);
    return { ...w, dest, sync, lists };
}

test('a country changed to no: the sync carries none of its cameras (N10a)', () => {
    const w = syncWorld();
    const seeds = fs.readdirSync(path.join(root, 'tools/maps/last-good')).sort();
    w.sync();
    assert.deepEqual(w.lists(), seeds);
    w.rule('AU', 'no');
    w.sync();
    assert.deepEqual(w.lists(), seeds.filter((f) => !f.startsWith('osm-au-')));
    w.rule('SG', 'no');
    w.sync();
    assert.deepEqual(w.lists(), ['osm-my-east.json', 'school-zones.json']);
});

test('a sync that cannot filter the kept lists is refused (N10a)', () => {
    for (const damage of [
        (w) => w.put('tools/maps/last-good/osm-au-vic.json', '{"records":'),
        (w) => w.put(RULES, '{"countries":'),
    ]) {
        const w = syncWorld();
        damage(w);
        const r = w.sync();
        assert.equal(r.status, 1, r.stdout + r.stderr);
        assert.match(r.stderr, /Stopped: the kept camera lists cannot be filtered/);
        assert.deepEqual(fs.readdirSync(w.dest).filter((f) => f !== '.git'), []);
    }
});

test('a camera of a blocked country just beyond the region box is dropped, and the gate passes (N10c)', () => {
    const w = world();
    w.put('tools/maps/.cache/osm-my-peninsular/sel.opl', `${node(3, 1.45, 103.75, 'highway=speed_camera')}\n${node(10, 6.85, 101.25, 'highway=speed_camera')}\n${sel}`);
    const r = w.build(['my-peninsular']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('my-peninsular'), WITH_SG);
    assert.doesNotMatch(r.said, /6\.85|101\.25/);
    const gate = w.gate(['my-peninsular']);
    assert.equal(gate.status, 0, gate.said);
});

test('a camera on Batam is not in the Singapore pack (N10d)', () => {
    const { regions } = JSON.parse(fs.readFileSync(path.join(root, 'tools/maps/regions.json'), 'utf8'));
    assert.deepEqual(regions.find((r) => r.id === 'sg').neighbours, ['MY', 'ID']);
    const w = world();
    w.put('tools/maps/.cache/osm-sg/sel.opl', `${node(30, 1.13, 104.05, 'highway=speed_camera')}\n${sel}`);
    const r = w.build(['sg']);
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.cameras('sg'), SINGAPORE);
    assert.equal(w.gate(['sg']).status, 0);
});

test('a damaged country list is reported as that, not as a crash (N10e)', () => {
    const w = world();
    w.put(RULES, '{"countries":');
    const r = w.build(['sg']);
    assert.equal(r.status, 1, r.said);
    assert.match(r.issue, /"failed":\[\{"id":"sg","type":"cameras","message":"camera-rules\.json cannot be used/);
    const report = path.join(w.repo, 'report.jsonl');
    const crashed = spawnSync(process.execPath, [path.join(w.repo, 'tools/maps/failures.mjs'), 'crashed', 'sg'],
        { encoding: 'utf8', env: { ...process.env, MAPS_REPORT: report, GITHUB_STEP_SUMMARY: '' } });
    assert.equal(crashed.status, 0, crashed.stderr);
    assert.doesNotMatch(crashed.stderr + fs.readFileSync(report, 'utf8'), /out of memory/);
});

test('an open border of an allowed neighbour is noted for the issue (N10f)', () => {
    const open = countryBorders({ MY: MY_BOX, BN: [2.0, 104.0, 3.0, 104.5] }).replace(/,w710@outer/, '').replace(/w710@outer,/, '');
    const w = mixed({ MY: MY_BOX });
    w.put('tools/maps/.cache/osm-my-peninsular/countries.opl', open);
    const r = w.build(['my-peninsular']);
    assert.equal(r.status, 0, r.said);
    assert.match(r.issue, /"list":\{"id":"my-peninsular","text":"no usable outline of BN: its cameras are left out","open":true\}/);
});
