// The last good source lists (DECISIONS R54): when a new camera or school-zone list is not used, what is built instead, and what
// is said. The network is a fake fetch. Run: node --test tools/maps/sources.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { spawnSync } from 'node:child_process';
import { setup, sel, node } from './test-fixtures.mjs';
import { choose, vanished, warningText, ASSET } from './sources.mjs';

const at = (i, dLat = 0) => ({ lat: 1.31 + i * 0.002 + dLat, lon: 103.75 });
const list = (n, date = '2026-01-01') => ({ date, records: Array.from({ length: n }, (_, i) => at(i)) });
const short = (n, gone) => ({ date: '2026-02-01', records: list(n).records.slice(gone) });
const pick = (key, next, last, accepted = false) => choose(key, async () => next, last, { accepted, region: 'sg' });

test('a list is refused from 3 vanished records that are also more than a tenth; mobile sites from 2 and more than half', async () => {
    for (const [key, n, gone, refused] of [
        ['sg-speed', 20, 2, false], ['sg-speed', 20, 3, true], ['sg-speed', 40, 4, false], ['sg-speed', 40, 5, true],
        ['school-zones', 30, 3, false], ['school-zones', 30, 4, true], ['osm-au-wa', 10, 3, true], ['osm-au-wa', 10, 2, false],
        ['sg-mobile', 8, 4, false], ['sg-mobile', 8, 5, true],
    ]) {
        const r = await pick(key, short(n, gone), list(n));
        assert.equal(r.fresh, !refused, `${key} ${gone} of ${n}`);
        assert.equal(r.list.records.length, refused ? n : n - gone);
    }
});

test('the 3 mobile sites (R56): one gone is taken, two or all three keep the last good list and warn', async () => {
    for (const [gone, refused] of [[1, false], [2, true], [3, true]]) {
        // the gone sites are moved about 330 m, so the new list always holds 3
        const next = { date: '2026-02-01', records: list(3).records.map((r, i) => (i < gone ? at(i, 0.003) : r)) };
        const r = await pick('sg-mobile', next, list(3));
        assert.equal(r.fresh, !refused, `${gone} of 3`);
        assert.equal(r.problem, `${gone} of 3 vanished`);
        assert.equal(!!r.small, !refused);
    }
});

test('a record counts as still there within 100 m', () => {
    assert.equal(vanished([at(0)], [at(0, 0.0008)]).length, 0);
    assert.equal(vanished([at(0)], [at(0, 0.0010)]).length, 1);
});

test('the warning names the list, how many of how many vanished, up to five places, the date used and how to take the new one', async () => {
    const r = await pick('sg-speed', short(20, 7), list(20, '2024-06-06'));
    assert.equal(warningText('sg-speed', r, ['sg']), 'Singapore speed cameras (data.gov.sg): 7 of 20 vanished; the list of 2024-06-06 was used. '
        + 'Gone: 1.31000, 103.75000; 1.31200, 103.75000; 1.31400, 103.75000; 1.31600, 103.75000; 1.31800, 103.75000. '
        + 'If the change is real, run again with accept: sg.');
    const empty = await pick('sg-mobile', list(0), list(8));
    assert.equal(warningText('sg-mobile', empty, ['sg']), 'Singapore mobile camera sites (data.gov.sg): the new list is empty; the list of 2026-01-01 was used.');
});

test('accept takes a short list, never an empty or unreadable one', async () => {
    assert.equal((await pick('sg-speed', short(20, 7), list(20), true)).fresh, true);
    assert.equal((await pick('sg-speed', list(0), list(20), true)).fresh, false);
    const broken = await choose('sg-speed', async () => { throw new Error('columns not found'); }, list(20), { accepted: true, region: 'sg' });
    assert.equal(broken.fresh, false);
});

test('with no last good list a bad one holds the region back; a region without OpenStreetMap cameras is not bad', async () => {
    await assert.rejects(pick('sg-speed', list(0), undefined), /Singapore speed cameras .*empty.*no last good list/);
    assert.equal((await pick('osm-my-east', list(0), undefined)).fresh, true);
    assert.equal((await pick('osm-my-east', list(0), list(0))).fresh, true);
});

/* Builds with the fixtures: the lists of a good first build are the last good ones. */

const DATASETS = {
    'sg-speed': 'tools/speed-cameras/.cache/d_983804de2bc016f53e44031d85d1ec8a.csv',
    'sg-mobile': 'tools/speed-cameras/.cache/d_e411f01a5ac504f88434d7a02388c9ce.geojson',
    'school-zones': 'tools/osm-limits/.cache/lta-school-zone.geojson',
};
const FAKE_FETCH = `
const mode = process.env.FAKE_FETCH;
globalThis.fetch = async (url) => {
    if (mode === '429') return new Response('slow down', { status: 429 });
    if (String(url).includes('poll-download')) return Response.json({ data: { url: 'https://files.test/list' } });
    if (String(url).includes('metadata')) return Response.json({ data: { lastUpdatedAt: '2026-12-01T00:00:00+08:00' } });
    if (mode === 'error-body') return new Response('{"code":24,"errorMsg":"Dataset not found"}');
    if (mode === 'empty') return new Response(String(url) && process.env.FAKE_EMPTY);
    return new Response('<html>not the file</html');
};
`;

const unpack = (file) => JSON.parse(zlib.gunzipSync(fs.readFileSync(file))).lists;
/** Four cameras, so that a drop can reach three. */
const FOUR = 'type_of_speed_camera,location_latitude,location_longitude\n' + [0, 1, 2, 3].map((i) => `Fixed,1.36,${(103.75 + i * 0.003).toFixed(3)}\n`).join('');
/** The same number of cameras, all elsewhere: a real-looking change. */
const moved = FOUR.replaceAll('1.36', '1.33');

/** A tree whose seed holds the fixture lists, as if a first build had published them. */
function seeded() {
    const s = setup();
    s.put(DATASETS['sg-speed'], FOUR);
    const first = path.join(s.repo, 'first');
    const r = s.build(['sg', 'my-east'], first);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    for (const [key, l] of Object.entries(unpack(path.join(first, ASSET)))) s.put(`tools/maps/last-good/${key}.json`, JSON.stringify(l));
    const preload = path.join(s.repo, 'fetch.mjs');
    fs.writeFileSync(preload, FAKE_FETCH);
    const report = path.join(s.repo, 'report.jsonl');
    const build = (args, env = {}) => {
        fs.rmSync(report, { force: true });
        return spawnSync(process.execPath, ['--import', preload, path.join(s.repo, 'tools/maps/build-pack.mjs'), '--out', s.dist, ...args],
            { encoding: 'utf8', env: { ...process.env, MAPS_RETRY_WAITS: '0 0', MAPS_REPORT: report, ...env } });
    };
    const warnings = () => (fs.existsSync(report) ? fs.readFileSync(report, 'utf8').trim().split('\n').map((l) => JSON.parse(l)) : [])
        .flatMap((l) => (l.list ? [l.list.text] : []));
    const kept = () => unpack(path.join(s.dist, ASSET));
    const cameras = (dir = s.dist) => spawnSync('unzip', ['-p', path.join(dir, 'sg.zip'), 'cameras.bin']).stdout.subarray(32);
    return { ...s, first, build, warnings, kept, cameras };
}

test('a normal run stores the new lists and warns nothing', () => {
    const s = seeded();
    s.put(DATASETS['sg-speed'], FOUR + 'Fixed,1.38,103.75\n');
    const r = s.build(['sg']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.deepEqual(s.warnings(), []);
    assert.equal(s.kept()['sg-speed'].records.length, 5);
    assert.deepEqual(Object.keys(s.kept()).sort(), ['osm-my-east', 'osm-sg', 'school-zones', 'sg-mobile', 'sg-speed']);
});

for (const [key, file] of Object.entries(DATASETS)) {
    for (const mode of ['429', 'error-body', 'unreadable', 'empty']) {
        test(`${key}, download ${mode}: the region is built with the last good list, says so and keeps it`, () => {
            const s = seeded();
            fs.rmSync(path.join(s.repo, file));
            const empty = key === 'sg-speed' ? 'type_of_speed_camera,location_latitude,location_longitude\n' : '{"features":[]}';
            const r = s.build(['sg'], { FAKE_FETCH: mode, FAKE_EMPTY: empty });
            assert.equal(r.status, 0, r.stdout + r.stderr);
            assert.equal(s.warnings().length, 1, r.stdout);
            assert.match(s.warnings()[0], /the list of 20\d\d-\d\d-\d\d was used\.$/);
            assert.deepEqual(s.kept()[key], unpack(path.join(s.first, ASSET))[key]);
            assert.deepEqual(s.cameras(), s.cameras(s.first), 'the same camera records as a normal build');
            assert.ok(!fs.existsSync(path.join(s.repo, file)), 'a bad download does not stay in the cache');
        });
    }
}

test('OpenStreetMap cameras of one region gone: that region keeps them, the other is built as usual', () => {
    const s = seeded();
    s.put('tools/maps/.cache/osm-sg/sel.opl', sel.split('\n').filter((l) => !l.includes('speed_camera')).join('\n'));
    const r = s.build(['sg', 'my-east']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.equal(s.warnings().length, 1);
    assert.match(s.warnings()[0], /^OpenStreetMap cameras of sg: the new list is empty/);
    assert.deepEqual(s.cameras(), s.cameras(s.first));
    assert.equal(s.kept()['osm-sg'].records.length, 1);
});

test('accept with a real drop takes the new list; not on the monthly run', () => {
    const s = seeded();
    s.put(DATASETS['sg-speed'], moved);
    assert.equal(s.build(['sg']).status, 0);
    assert.match(s.warnings()[0], /^Singapore speed cameras \(data\.gov\.sg\): 4 of 4 vanished; .*accept: sg\.$/);
    assert.equal(s.kept()['sg-speed'].records[0].lat, 1.36, 'a refused list is not stored');
    assert.equal(s.build(['sg', '--accept', 'sg']).status, 0);
    assert.equal(s.kept()['sg-speed'].records[0].lat, 1.33);
    assert.equal(s.build(['sg', '--accept', 'sg'], { GITHUB_EVENT_NAME: 'schedule' }).status, 0);
    assert.equal(s.warnings().length, 1);
});

test('a list two regions use is warned for both, with both in the accept hint', () => {
    const s = seeded();
    s.put(DATASETS['sg-speed'], moved);
    assert.equal(s.build(['sg', 'my-peninsular']).status, 0);
    assert.equal(s.warnings().length, 2);
    assert.equal(new Set(s.warnings()).size, 1);
    assert.match(s.warnings()[0], /accept: sg my-peninsular\.$/);
});

test('no last good list at all: the region is held back, and nothing of it is stored', () => {
    const s = setup();
    s.put(DATASETS['sg-mobile'], '{"features":[]}');
    const r = s.build(['sg', 'my-east']);
    assert.equal(r.status, 1);
    assert.match(r.stderr, /HELD BACK sg: Singapore mobile camera sites.*no last good list/);
    assert.ok(fs.existsSync(path.join(s.dist, 'my-east.zip')));
    assert.deepEqual(Object.keys(unpack(path.join(s.dist, ASSET))), ['osm-my-east']);
});

test('the asset wins over the seed, older or not; a missing or broken one leaves the seed', () => {
    const s = seeded();
    const ref = path.join(s.repo, 'reference');
    fs.cpSync(s.first, ref, { recursive: true });
    const asset = path.join(ref, ASSET);
    s.put(DATASETS['sg-speed'], moved);
    const older = { date: '2001-02-03', records: moved.trim().split('\n').slice(1).map((l, i) => ({ lat: Number(l.split(',')[1]), lon: Number(l.split(',')[2]), kind: 'fixed', bearing: null, src: 1, id: String(i + 1) })) };
    fs.writeFileSync(asset, zlib.gzipSync(JSON.stringify({ schemaVersion: 1, lists: { 'sg-speed': older } })));
    assert.equal(s.build(['sg', '--reference', ref]).status, 0);
    assert.deepEqual(s.warnings(), []);
    for (const broken of ['not gzip', zlib.gzipSync('{"lists":{"sg-speed":{"date":"x"}}}'), null]) {
        if (broken === null) fs.rmSync(asset);
        else fs.writeFileSync(asset, broken);
        const r = s.build(['sg', '--reference', ref]);
        assert.equal(r.status, 0, r.stdout + r.stderr);
        assert.match(s.warnings()[0] || '', /4 of 4 vanished/, 'compared with the seed');
    }
});

test('the bundled map follows the same rule', () => {
    const s = seeded();
    fs.rmSync(path.join(s.repo, DATASETS['sg-mobile']));
    const r = s.build(['--bundle', '--out', path.join(s.repo, 'bundle')], { FAKE_FETCH: '429' });
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.match(r.stdout, /WARNING Singapore mobile camera sites/);
});

/* The review of 3014b196 (R57). */

const speedList = (n) => 'type_of_speed_camera,location_latitude,location_longitude\n' + Array.from({ length: n }, (_, i) => `Fixed,1.36,${(103.71 + i * 0.003).toFixed(3)}\n`).join('');

/** Last good: 20 speed cameras. New: 8 of them. */
function dropped() {
    const s = seeded();
    s.put(DATASETS['sg-speed'], speedList(20));
    fs.rmSync(path.join(s.repo, 'tools/maps/last-good/sg-speed.json'));
    assert.equal(s.build(['sg'], {}).status, 0);
    s.put('tools/maps/last-good/sg-speed.json', JSON.stringify(s.kept()['sg-speed']));
    s.put(DATASETS['sg-speed'], speedList(8));
    const summary = path.join(s.repo, 'summary.md');
    const run = (args, env = {}) => {
        fs.rmSync(summary, { force: true });
        return s.build(args, { GITHUB_STEP_SUMMARY: summary, ...env });
    };
    const said = () => (fs.existsSync(summary) ? fs.readFileSync(summary, 'utf8') : '');
    const entries = () => fs.readFileSync(path.join(s.repo, 'report.jsonl'), 'utf8').trim().split('\n').map((l) => JSON.parse(l));
    return { ...s, run, said, entries };
}

for (const [name, plant] of [
    ['the limits', (s) => {
        const ref = path.join(s.repo, 'published');
        assert.equal(s.build(['sg'], {}).status, 0);
        fs.cpSync(s.dist, ref, { recursive: true });
        const file = path.join(s.repo, 'tools/maps/build-pack.mjs');
        const src = fs.readFileSync(file, 'utf8');
        fs.writeFileSync(file, src.replace('w.my = !(c && outline.contains(c.lat, c.lon));', 'w.my = true;'));
        return ['--reference', ref];
    }],
    ['its outline', (s) => {
        s.put('tools/maps/.cache/osm-sg/sg-outline.opl', '');
        s.put('tools/maps/outlines/sg.json', 'not json');
        s.put('tools/maps/.cache/osm-sg/sel.opl', sel.split('\n').filter((l) => !l.includes('speed_camera')).join('\n'));
        return [];
    }],
]) {
    test(`held back by ${name} while its cameras drop 20 to 8: the message names the list (R57a)`, () => {
        const s = dropped();
        const args = plant(s);
        const r = s.run(['sg', ...args]);
        assert.equal(r.status, 1, r.stdout + r.stderr);
        for (const text of [r.stderr, s.said()]) assert.match(text, /Singapore speed cameras \(data\.gov\.sg\): 12 of 20 vanished\. Gone: 1\.36000, /);
        const [failed] = s.entries().flatMap((l) => l.failed || []);
        assert.match(failed.lists.join(' '), /12 of 20 vanished/);
        if (name === 'its outline') assert.match(failed.lists.join(' '), /OpenStreetMap cameras of sg: the new list is empty/);
    });
}

test('accept takes a list that dropped 20 to 8 and says so (R57a)', () => {
    const s = dropped();
    const r = s.run(['sg', '--accept', 'sg']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    const [entry] = s.entries().flatMap((l) => (l.list ? [l.list] : []));
    assert.equal(entry.taken, true);
    assert.match(entry.text, /^Singapore speed cameras \(data\.gov\.sg\): 12 of 20 vanished; the new list of 2024-06-06 was taken by accept and is now the last good list for every region\. Gone: 1\.36000, /);
    assert.match(r.stdout, /WARNING sg: .*12 of 20 vanished/);
    assert.match(s.said(), /12 of 20 vanished/);
    assert.equal(s.kept()['sg-speed'].records.length, 8);
});

test('accept for sg with my-peninsular also built: the region that refused keeps the last good list stored (R57a, R54e)', () => {
    const s = dropped();
    const r = s.run(['sg', 'my-peninsular', '--accept', 'sg']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    const lists = s.entries().flatMap((l) => (l.list ? [l.list] : []));
    const taken = lists.find((l) => l.taken);
    assert.equal(taken.id, 'sg');
    assert.doesNotMatch(taken.text, /is now the last good list/);
    const refused = lists.find((l) => !l.taken);
    assert.equal(refused.id, 'my-peninsular');
    assert.match(refused.text, /the list of 2024-06-06 was used.*accept: sg my-peninsular\.$/);
    assert.equal(s.kept()['sg-speed'].records.length, 20);
});

test('a smaller loss is a line in the summary and nothing for the issue (R57e)', () => {
    const s = dropped();
    s.put(DATASETS['sg-speed'], speedList(18));
    const r = s.run(['sg']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.match(s.said(), /^Singapore speed cameras \(data\.gov\.sg\): 2 of 20 vanished; the new list was used\. Gone: /m);
    assert.deepEqual(s.warnings(), []);
    assert.ok(!r.stdout.includes('::warning'));
});

for (const [what, key, plant] of [
    ['a latitude without its point', 'sg-speed', (s) => s.put(DATASETS['sg-speed'], speedList(20) + 'Fixed,1360937,103.74\n')],
    ['latitude and longitude swapped', 'sg-mobile', (s) => s.put(DATASETS['sg-mobile'], JSON.stringify({ features: [{ geometry: { type: 'Point', coordinates: [1.37, 103.76] }, properties: {} }] }))],
    ['a camera on another continent', 'osm-sg', (s) => s.put('tools/maps/.cache/osm-sg/sel.opl', `${sel}${node(2, 48.1, 11.5, 'highway=speed_camera')}\n`)],
]) {
    test(`${what} (${key}): the whole list is left, the region is built with the last good one (R57d)`, () => {
        const s = dropped();
        s.put(DATASETS['sg-speed'], speedList(20));
        plant(s);
        // every neighbour allowed: in a restricted region a camera outside the outlines is dropped instead (N10c)
        const rules = path.join(s.repo, 'tools/maps/camera-rules.json');
        fs.writeFileSync(rules, fs.readFileSync(rules, 'utf8').replace('"countries": [', '"countries": [{"code":"ID","name":"Indonesia","cameras":"yes","reason":"test","source":"test","checked":"2026-12-22"},'));
        const r = s.run(['sg', '--accept', 'sg']);
        assert.equal(r.status, 0, r.stdout + r.stderr);
        assert.match(s.warnings().join(' '), /a record that is no place in its region \(.*the list of 20\d\d-\d\d-\d\d was used\.$/);
        assert.deepEqual(s.kept()[key].records, JSON.parse(fs.readFileSync(path.join(s.repo, `tools/maps/last-good/${key}.json`), 'utf8')).records);
    });
}

test('an asset of another version, or with an empty or incomplete list, leaves the seed for that list (R57c)', () => {
    const s = dropped();
    const ref = path.join(s.repo, 'reference');
    fs.mkdirSync(ref);
    // sg is published, as on the release: a region that never was would be checked as a first pack
    fs.writeFileSync(path.join(ref, 'manifest.json'), '{"packs":[{"id":"sg"}]}');
    const whole = { date: '2001-02-03', records: [{ lat: 1.36, lon: 103.71, kind: 'fixed', bearing: null, src: 1, id: '1' }] };
    const without = (field) => ({ date: '2001-02-03', records: [{ ...whole.records[0], [field]: undefined }] });
    const assets = [
        { schemaVersion: 2, lists: { 'sg-speed': whole } },
        ...[{ date: '2001-02-03', records: [] }, without('id'), without('kind'), without('src'), { ...whole, date: 'x' }]
            .map((list) => ({ schemaVersion: 1, lists: { 'sg-speed': list } })),
    ];
    for (const asset of assets) {
        fs.writeFileSync(path.join(ref, ASSET), zlib.gzipSync(JSON.stringify(asset)));
        const r = s.run(['sg', '--reference', ref]);
        assert.equal(r.status, 0, r.stdout + r.stderr);
        assert.match(s.warnings().join(' '), /12 of 20 vanished/, JSON.stringify(asset));
        assert.match(s.said(), /last-good-sources\.json\.gz .*the lists in the repository are used/);
    }
});
