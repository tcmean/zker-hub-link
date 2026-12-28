// Refused downloads (DECISIONS R58): the long retry of the map data and the choice of regions on the schedule. curl, sleep, date
// and gh are fakes: the clock only moves when the script sleeps. Run: node --test tools/maps/downloads.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { setup, tmp } from './test-fixtures.mjs';

/** fetch-extract.sh in a copy of the tools: the server refuses until `until` seconds on the fake clock, or answers `code`. */
function server() {
    const s = setup();
    const bin = tmp();
    const state = tmp();
    const script = (name, body) => fs.writeFileSync(path.join(bin, name), '#!/usr/bin/env bash\n' + body, { mode: 0o755 });
    fs.writeFileSync(path.join(state, 'clock'), '0\n');
    script('sleep', `echo $(( $(cat "${state}/clock") + $1 )) > "${state}/clock"; echo "$1" >> "${state}/sleeps"`);
    script('date', `[ "$1" = +%s ] && exec cat "${state}/clock"; exec /usr/bin/date "$@"`);
    script('curl', `
out=''; url=''; w=''
while [ $# -gt 0 ]; do case "$1" in -o) out="$2"; shift 2 ;; -w) w=1; shift 2 ;; http*) url="$1"; shift ;; *) shift ;; esac; done
echo "$url $(cat "${state}/clock")" >> "${state}/curls"
if [ -n "\${FAKE_404:-}" ]; then [ -z "$w" ] || printf 404; echo "curl: (22) 404" >&2; exit 22; fi
if [ "$(cat "${state}/clock")" -lt "\${FAKE_UNTIL:-0}" ]; then [ -z "$w" ] || printf 000; echo "curl: (7) Failed to connect" >&2; exit 7; fi
# a transfer that breaks after 1000 s, for the first FAKE_BREAKS tries of the extract
case "$url" in *.pbf)
    n=$(( $(cat "${state}/pbfs" 2>/dev/null || echo 0) + 1 )); echo $n > "${state}/pbfs"
    if [ $n -le "\${FAKE_BREAKS:-0}" ]; then echo $(( $(cat "${state}/clock") + 1000 )) > "${state}/clock"; printf p > "$out"; printf 206; exit 18; fi ;;
esac
sum=$(printf pbf | md5sum | cut -d' ' -f1)
case "$url" in *.md5) echo "$sum  f" > "$out" ;; *) printf pbf > "$out" ;; esac
[ -z "$w" ] || printf 200
`);
    script('osmium', `[ "$1" != fileinfo ] || echo 2026-12-20T00:00:00Z
while [ $# -gt 0 ]; do [ "$1" != -o ] || : > "$2"; shift; done`);
    const extract = (ids, env = {}) => spawnSync('bash', ['tools/maps/fetch-extract.sh', ...ids],
        { cwd: s.repo, encoding: 'utf8', env: { ...process.env, PATH: `${bin}:${process.env.PATH}`, ...env } });
    const lines = (f) => (fs.existsSync(path.join(state, f)) ? fs.readFileSync(path.join(state, f), 'utf8').trim().split('\n') : []);
    return { ...s, extract, curls: () => lines('curls').map((l) => l.split(' ')), sleeps: () => lines('sleeps').map(Number) };
}

test('refused for 14 minutes, then served: the file is fetched', () => {
    const w = server();
    const r = w.extract(['sg'], { FAKE_UNTIL: '840' });
    assert.equal(r.status, 0, r.stdout + r.stderr);
    assert.deepEqual(w.sleeps().slice(0, 4), [30, 60, 120, 180]);
    assert.ok(Number(w.curls().at(-1)[1]) <= 900);
});

test('refused to the end: 15 minutes, then the region fails', () => {
    const w = server();
    const r = w.extract(['sg'], { FAKE_UNTIL: '999999' });
    assert.equal(r.status, 1);
    assert.match(r.stderr, /sg: download: could not download .*\.md5/);
    assert.equal(w.sleeps().reduce((a, b) => a + b, 0), 900);
    assert.equal(w.curls().length, 8);
});

test('a 404 stops at once', () => {
    const w = server();
    assert.equal(w.extract(['sg'], { FAKE_404: '1' }).status, 1);
    assert.equal(w.curls().length, 1);
    assert.deepEqual(w.sleeps(), []);
});

test('after the first file gave up, every other file of that server gets one try', () => {
    const w = server();
    assert.equal(w.extract(['sg', 'my-east', 'au-wa'], { FAKE_UNTIL: '999999' }).status, 1);
    assert.equal(w.curls().length, 10);
    assert.equal(w.sleeps().reduce((a, b) => a + b, 0), 900);
    // the next run of the script starts afresh
    assert.equal(w.extract(['sg'], { FAKE_UNTIL: '999999' }).status, 1);
    assert.equal(w.curls().length, 18);
});

test('a slow download that breaks after 15 minutes is resumed, three times at most (R60)', () => {
    const once = server();
    assert.equal(once.extract(['sg'], { FAKE_BREAKS: '1' }).status, 0);
    const w = server();
    assert.equal(w.extract(['sg'], { FAKE_BREAKS: '99' }).status, 1);
    assert.equal(w.curls().filter(([url]) => url.endsWith('.pbf')).length, 4);
});

const IDS = ['sg', 'my-peninsular', 'my-east', 'au-vic', 'au-nsw', 'au-qld', 'au-wa', 'au-sa', 'au-tas', 'au-nt', 'nz',
    'nl-north', 'nl-overijssel', 'nl-gelderland', 'nl-north-holland', 'nl-south-holland', 'nl-south', 'dk-west', 'dk-east', 'no-vest', 'no-ost', 'no-north', 'se-skane', 'se-gotaland-west', 'se-gotaland-east', 'se-svealand-east', 'se-svealand-west', 'se-norrland', 'ae'];

/** The schedule's choice with a release whose packs have these dates (null: no release). */
function choose(today, dates) {
    const s = setup();
    const bin = tmp();
    const manifest = path.join(bin, 'manifest.json');
    if (dates) fs.writeFileSync(manifest, JSON.stringify({ packs: Object.entries(dates).map(([id, dataDate]) => ({ id, dataDate })) }));
    fs.writeFileSync(path.join(bin, 'gh'), `#!/usr/bin/env bash
[ -f "${manifest}" ] || { echo "release not found" >&2; exit 1; }
[ "$1" != api ] || { echo '[]'; exit; }
while [ "$1" != -O ]; do shift; done; cp "${manifest}" "$2"
`, { mode: 0o755 });
    const file = (n) => path.join(bin, n);
    const r = spawnSync(process.execPath, [path.join(s.repo, 'tools/maps/failures.mjs'), 'stale'], {
        encoding: 'utf8',
        env: { ...process.env, PATH: `${bin}:${process.env.PATH}`, MAPS_TODAY: today, GITHUB_ENV: file('env'), GITHUB_OUTPUT: file('out'), MAPS_REPORT: file('report') },
    });
    assert.equal(r.status, 0, r.stderr);
    const read = (n) => (fs.existsSync(file(n)) ? fs.readFileSync(file(n), 'utf8') : '');
    return { env: read('env'), out: read('out'), chosen: JSON.parse(read('report')).chosen };
}

const all = (date, more = {}) => ({ ...Object.fromEntries(IDS.map((id) => [id, date])), ...more });

for (const [name, today, dates, chosen] of [
    ['day 1, a month-old release: all', '2027-01-01', all(20261201), IDS],
    ['day 2 after a good day 1: none', '2027-01-02', all(20261231), []],
    ['day 3, five days old over the month end: none', '2027-01-03', all(20261229), []],
    ['day 3, six days old: all', '2027-01-03', all(20261228), IDS],
    ['day 2, two regions failed on day 1: those', '2027-03-02', all(20270228, { sg: 20270201, 'au-wa': 20270201 }), ['sg', 'au-wa']],
    ['a region never published', '2027-01-02', { sg: 20261231 }, IDS.slice(1)],
    ['no release yet: all', '2027-01-01', null, IDS],
]) {
    test(`the schedule, ${name}`, () => {
        const r = choose(today, dates);
        assert.deepEqual(r.chosen, chosen);
        assert.equal(r.env, chosen.length ? `MAP_REGIONS=${chosen.join(' ')}\n` : '');
        assert.equal(r.out, chosen.length ? '' : 'none=true\n');
    });
}

test('the workflow: three days, the choice only on the schedule, and nothing is downloaded when nothing is old', () => {
    const yml = fs.readFileSync(path.join(setup().repo, 'tools/maps/build-maps.yml'), 'utf8');
    assert.match(yml, /cron: '0 3 1-3 \* \*'/);
    const steps = yml.split('\n  report-issue:')[0].split(/\n {6}- /);
    const at = (name) => steps.findIndex((b) => b.startsWith(`name: ${name}\n`));
    const choice = steps[at('Choose the regions to build')];
    assert.match(choice, /if: \$\{\{ github\.event_name == 'schedule' \}\}/);
    assert.match(choice, /run: node tools\/maps\/failures\.mjs stale/);
    for (const name of ['Install osmium-tool and zip', 'Download the published packs', 'Extract regions from Geofabrik PBFs']) {
        assert.ok(at(name) > at('Choose the regions to build'), name);
        assert.match(steps[at(name)], /if: \$\{\{ steps\.choose\.outputs\.none != 'true' \}\}/, name);
    }
});
