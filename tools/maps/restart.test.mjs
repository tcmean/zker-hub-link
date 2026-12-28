// When a region fails or is held back the run says how to restart just that region (DECISIONS R34). Network, gh and osmium are
// fakes. Run: node --test tools/maps/restart.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync, execFileSync } from 'node:child_process';
import { setup, tmp, square, node, way, S, W, N, E } from './test-fixtures.mjs';
import { eachRecord } from './compare.mjs';
import { decode as decodeCameras } from '../speed-cameras/cameras.mjs';
import { decodeBackground } from '../osm-limits/build-background.mjs';

const IDS = ['sg', 'my-peninsular', 'my-east', 'au-vic', 'au-nsw', 'au-qld', 'au-wa'];
const PBF = 'malaysia-singapore-brunei-latest.osm.pbf';

/**
 * A copy of the tools with fake curl, osmium and gh. The fake network serves the fixture extracts; FAKE_CURL_FAILS=<n> makes the
 * first n curl calls fail, FAKE_MD5 answers a wrong checksum, FAKE_OSMIUM=<id> breaks that region, FAKE_GH=down breaks gh.
 */
function world(opts) {
    const s = setup(opts);
    const bin = tmp();
    const published = tmp();
    const state = tmp();
    // what the fake osmium cuts: the fixtures, set aside, and the caches emptied as on a clean machine
    const cache = path.join(s.repo, 'tools/maps/.cache');
    const source = path.join(state, 'source');
    fs.cpSync(cache, source, { recursive: true });
    fs.rmSync(cache, { recursive: true });
    const script = (name, body) => fs.writeFileSync(path.join(bin, name), '#!/usr/bin/env bash\n' + body, { mode: 0o755 });
    // the clock of the download's retry: it moves only when a script sleeps
    fs.writeFileSync(path.join(state, 'clock'), '0\n');
    fs.writeFileSync(path.join(state, 'pbf'), 'pbf');
    script('sleep', `echo $(( $(cat "${state}/clock") + $1 )) > "${state}/clock"`);
    script('date', `[ "$1" = +%s ] && exec cat "${state}/clock"; exec /usr/bin/date "$@"`);
    script('curl', `
n=$(( $(cat "${state}/curls" 2>/dev/null || echo 0) + 1 )); echo $n > "${state}/curls"
[ $n -gt "\${FAKE_CURL_FAILS:-0}" ] || exit 7
out=''; url=''
while [ $# -gt 0 ]; do case "$1" in -o) out="$2"; shift 2 ;; http*) url="$1"; shift ;; *) shift ;; esac; done
[ -z "\${FAKE_CURL_BLOCK:-}" ] || [[ "$url" != *"$FAKE_CURL_BLOCK"* ]] || exit 7
pbf="${state}/pbf"; [ -z "\${FAKE_PBF:-}" ] || pbf="$FAKE_PBF"
sum=$(md5sum "$pbf" | cut -d' ' -f1)
case "$url" in *.md5) echo "\${FAKE_MD5:-$sum}  f" > "$out" ;; *) cp "$pbf" "$out" ;; esac
`);
    script('osmium', `
args=("$@"); out=''
for ((i = 0; i < $#; i++)); do [ "\${args[i]}" != -o ] || out="\${args[i+1]}"; done
if [ "$1" = fileinfo ]; then echo 2026-12-20T00:00:00Z; exit; fi
id=$(echo "$*" | grep -oE 'osm-[a-z-]+/' | head -n 1); id=\${id#osm-}; id=\${id%/}
if [ -n "$id" ] && [ "$id" = "\${FAKE_OSMIUM:-}" ]; then echo "osmium: broken input for $id" >&2; exit 1; fi
[ -n "$out" ] || exit 0
name=$(basename "$out")
if [ -f "${source}/osm-$id/\${name%.part}" ]; then cp "${source}/osm-$id/\${name%.part}" "$out"; else : > "$out"; fi
`);
    script('gh', `
echo "gh $*" >> "${state}/gh"
[ "\${FAKE_GH:-}" != down ] || { echo "error connecting to api.github.com" >&2; exit 1; }
case "$1 $2" in
    "label "*) ;;
    "issue list") ;;
    "issue create") while [ "$1" != --body-file ]; do shift; done; cp "$2" "${state}/issue.md" ;;
    "api repos/"*) "${process.execPath}" -e '
const fs = require("fs"), d = process.argv[1];
console.log(JSON.stringify(fs.readdirSync(d).map((name) => { const b = fs.readFileSync(d + "/" + name);
    return { name, size: b.length, digest: process.env.FAKE_NO_DIGEST ? null : "sha256:" + require("crypto").createHash("sha256").update(b).digest("hex") }; })));' "${published}" ;;
    "release view")
        case "$*" in *--json*) [ -n "$(ls -A "${published}")" ] || { echo "release not found" >&2; exit 1; } ;; esac
        case "$*" in
            *".assets[].name"*) ls "${published}" ;;
            *--json*) "${process.execPath}" -e '
const fs = require("fs"), d = process.argv[1];
console.log(JSON.stringify(fs.readdirSync(d).map((name) => { const b = fs.readFileSync(d + "/" + name);
    return { name, size: b.length }; })));' "${published}" ;;
        esac ;;
    "release download")
        case "$*" in
            *" -O "*) while [ "$1" != -O ]; do shift; done; cp "${published}/manifest.json" "$2" ;;
            *) to=''; pats=()
                while [ $# -gt 0 ]; do case "$1" in -D) to="$2"; shift ;; -p) pats+=("$2"); shift ;; esac; shift; done
                for p in "\${pats[@]}"; do
                    if [ "$p" = last-good-sources.json.gz ] && [ -n "\${FAKE_LISTS:-}" ]; then
                        case "$FAKE_LISTS" in
                            404) echo "HTTP 404: Not Found" >&2; exit 1 ;;
                            cut) head -c 40 "${published}/$p" > "$to/$p" ;;
                            half) head -c 40 "${published}/$p" > "$to/$p"; echo "unexpected EOF" >&2; exit 1 ;;
                        esac
                    else cp "${published}"/$p "$to/"; fi
                done ;;
        esac ;;
    "release upload")
        [ -z "\${FAKE_UPLOAD_REFUSED:-}" ] || { echo "HTTP 403" >&2; exit 1; }
        shift 3
        for f in "$@"; do
            case "$f" in --repo|--clobber|*/zker-hub-link-maps) continue ;; esac
            [ "\${f##*/}" != "\${FAKE_UPLOAD_FAILS:-}" ] || exit 1
            cp "$f" "${published}/"
        done ;;
esac
exit 0
`);
    const summary = path.join(state, 'summary.md');
    const env = (extra = {}) => ({ ...process.env, PATH: `${bin}:${process.env.PATH}`, MAPS_RETRY_WAITS: '0 0', GITHUB_STEP_SUMMARY: '', ...extra });
    const run = (command, extra, input = '') => spawnSync('bash', ['-c', command], { cwd: s.repo, encoding: 'utf8', env: env(extra), input });
    const uploads = () => (fs.existsSync(path.join(state, 'gh')) ? fs.readFileSync(path.join(state, 'gh'), 'utf8') : '')
        .split('\n').filter((l) => l.startsWith('gh release upload'));
    /** A full published release: all seven entries, sg and my-east built from the fixtures, the rest placeholders. */
    const publish = () => {
        assert.equal(run('bash tools/maps/fetch-extract.sh sg my-east').status, 0);
        assert.equal(s.build(['sg', 'my-east'], published).status, 0);
        const m = s.json('manifest.json', published);
        const base = m.packs.find((p) => p.id === 'my-east');
        m.packs = IDS.map((id) => m.packs.find((p) => p.id === id)
            || { ...base, id, url: base.url.replace('my-east', id) });
        // the largest pack is what every other is measured against (more-regions N17.2), so it keeps its real size
        m.packs.find((p) => p.id === 'au-nsw').installedBytes = 17274366;
        fs.writeFileSync(path.join(published, 'manifest.json'), JSON.stringify(m));
        for (const id of IDS.filter((i) => i !== 'sg' && i !== 'my-east')) {
            fs.copyFileSync(path.join(published, 'my-east.zip'), path.join(published, `${id}.zip`));
        }
        fs.rmSync(path.join(published, 'held.json'));
        fs.rmSync(path.join(s.repo, 'tools/maps/.cache'), { recursive: true });
        fs.rmSync(path.join(state, 'curls'), { force: true });
    };
    return { ...s, run, env, uploads, publish, published, summary, state, source, bin };
}

/** The commands of the message, one per fenced block, as a person would copy them. */
const commandsIn = (text) => [...text.matchAll(/^```\n(.+)\n```$/gm)].map((m) => m[1]);
const restart = (ids) => [
    'bash tools/maps/fetch-published.sh',
    `bash tools/maps/fetch-extract.sh ${ids}`,
    `node --max-old-space-size=3500 tools/maps/build-pack.mjs --reference tools/maps/reference ${ids}`,
    'bash tools/maps/publish-maps.sh',
];
const gitHub = (ids) => `On GitHub: Actions > Build & Publish Offline Map Packs > Run workflow > regions: \`${ids}\``;
const buildIt = (w, ids, extra) => w.run(`node tools/maps/build-pack.mjs --reference tools/maps/reference ${ids}`, extra);

function failsWith(r, id, step, advice) {
    const out = r.stdout + r.stderr;
    assert.notEqual(r.status, 0, out);
    assert.match(out, new RegExp(`^${id}: ${step}: .*`, 'm'), out);
    assert.match(out, advice);
    assert.match(out, /Users keep the current version/);
    assert.ok(out.includes(gitHub(id)), out);
    assert.deepEqual(commandsIn(out), restart(id), out);
}

test('download failure: tried for 15 minutes, then "usually temporary" and the restart', () => {
    const w = world();
    const r = w.run('bash tools/maps/fetch-extract.sh sg', { FAKE_CURL_FAILS: '99' });
    failsWith(r, 'sg', 'download', /Usually temporary: restart/);
    assert.equal(fs.readFileSync(path.join(w.state, 'curls'), 'utf8').trim(), '8');
});

test('a download that passes on the second try gives no failure message', () => {
    const w = world();
    const r = w.run('bash tools/maps/fetch-extract.sh sg', { FAKE_CURL_FAILS: '1' });
    assert.equal(r.status, 0, r.stderr);
    assert.ok(!/Restart just|FAILED/.test(r.stdout + r.stderr), r.stderr);
});

test('checksum failure', () => {
    const w = world();
    failsWith(w.run('bash tools/maps/fetch-extract.sh sg', { FAKE_MD5: '0'.repeat(32) }), 'sg', 'checksum',
        /The download was damaged; the restart fetches it again/);
});

test('any other error carries its own message', () => {
    const w = world();
    failsWith(w.run('bash tools/maps/fetch-extract.sh sg', { FAKE_OSMIUM: 'sg' }), 'sg', 'error', /osmium: broken input for sg/);
});

test('all three outlines failed: the OSM relation, on the run summary and as an error line', () => {
    const w = world({ sides: [], kept: JSON.stringify({ areaKm2: 123.6, control: [['x', 1.35, 103.75, true]], rings: [] }) });
    assert.equal(w.run('bash tools/maps/fetch-extract.sh sg').status, 0);
    fs.mkdirSync(path.join(w.repo, 'tools/maps/reference'), { recursive: true });
    const r = buildIt(w, 'sg', { GITHUB_STEP_SUMMARY: w.summary, GITHUB_ACTIONS: 'true' });
    assert.notEqual(r.status, 0);
    const summary = fs.readFileSync(w.summary, 'utf8');
    assert.match(summary, /^sg: Singapore outline: /m);
    assert.match(summary, /check the border on OpenStreetMap relation 536780/);
    assert.match(summary, /no published version/);
    assert.ok(summary.includes(gitHub('sg')));
    assert.deepEqual(commandsIn(summary), restart('sg'));
    assert.match(r.stdout, /^::error title=Map region sg failed::Singapore outline: /m);
});

test('a fallback outline is a warning, not a failure', () => {
    const w = world({ sides: [] });
    assert.equal(w.run('bash tools/maps/fetch-extract.sh sg').status, 0);
    const r = w.run('node tools/maps/build-pack.mjs sg', { GITHUB_ACTIONS: 'true' });
    assert.equal(r.status, 0, r.stderr);
    assert.match(r.stdout, /^::warning title=Map region sg::a fallback Singapore outline was used \(step 3\)/m);
    assert.ok(!r.stdout.includes('Restart just'));
});

test('1% check: share, at most 10 example positions, "do not publish"; two failures give one combined restart', () => {
    const w = world();
    w.publish();
    assert.equal(w.run('bash tools/maps/fetch-published.sh').status, 0);
    assert.equal(w.run('bash tools/maps/fetch-extract.sh sg my-east', { FAKE_OSMIUM: 'my-east' }).status, 1);
    const file = path.join(w.repo, 'tools/maps/build-pack.mjs');
    const src = fs.readFileSync(file, 'utf8');
    fs.writeFileSync(file, src.replace('w.my = !(c && outline.contains(c.lat, c.lon));', 'w.my = true;'));
    const r = buildIt(w, 'sg my-east');
    const out = r.stdout + r.stderr;
    assert.equal(r.status, 1, out);
    assert.match(out, /^sg: limit check: .*/m);
    assert.match(out, /Do not publish it by hand\. Restart after a day/);
    assert.match(out, /9\d\.\d% of the sampled points lost their limit/);
    const examples = /Examples \(lat, lon\): (.*)/.exec(out)[1].split('; ');
    assert.equal(examples.length, 10);
    assert.match(examples[0], /^1\.3\d{4}, 103\.72\d+$/);
    assert.match(out, /^my-east: error: .*broken input for my-east/m);
    assert.equal(out.split('Restart just').length, 2, 'one restart for both');
    assert.ok(out.includes(gitHub('sg my-east')), out);
    assert.deepEqual(commandsIn(out), restart('sg my-east'));
});

test('the printed commands run as printed: one region on an empty folder keeps seven entries, uploads one zip and the manifest', () => {
    const w = world();
    w.publish();
    const failed = w.run('bash tools/maps/fetch-extract.sh sg', { FAKE_CURL_FAILS: '99' });
    fs.rmSync(path.join(w.state, 'curls'));
    for (const command of commandsIn(failed.stderr)) {
        // publish-maps.sh asks for the release tag to be typed
        const r = w.run(command, {}, command.includes('publish') ? 'maps-v1\n' : '');
        assert.equal(r.status, 0, `${command}\n${r.stdout}${r.stderr}`);
    }
    const dist = path.join(w.repo, 'tools/maps/dist');
    assert.deepEqual(w.json('manifest.json', dist).packs.map((p) => p.id), IDS);
    assert.deepEqual(w.json('held.json', dist).kept, IDS.slice(1));
    const uploads = w.uploads();
    assert.equal(uploads.length, 3, uploads.join('\n'));
    assert.match(uploads[0], /^gh release upload maps-v1 .*tools\/maps\/dist\/sg\.zip --repo /);
    assert.match(uploads[1], /dist\/manifest\.json /);
    assert.match(uploads[2], /dist\/last-good-sources\.json\.gz /);
});

test('published packs that cannot be read: nothing is built or uploaded, and the message says so', () => {
    const w = world();
    w.publish();
    const r = w.run('bash tools/maps/fetch-published.sh sg', { FAKE_GH: 'down' });
    assert.notEqual(r.status, 0);
    assert.match(r.stderr, /published manifest cannot be read, so nothing was uploaded/);
    assert.ok(r.stderr.includes(gitHub('sg')), r.stderr);
    const b = buildIt(w, 'sg');
    assert.notEqual(b.status, 0);
    assert.match(b.stderr, /fetch-published\.sh/);
    assert.deepEqual(w.uploads(), []);
});

test('the workflow input: only known region ids pass', () => {
    const w = world();
    const envFile = path.join(w.state, 'env');
    const check = (regions) => w.run('node tools/maps/failures.mjs regions', { REGIONS: regions, GITHUB_ENV: envFile });
    assert.equal(check(' sg   my-peninsular\n').status, 0);
    assert.equal(fs.readFileSync(envFile, 'utf8'), 'MAP_REGIONS=sg my-peninsular\nMAP_ACCEPT=\n');
    assert.equal(check('').status, 0);
    for (const bad of ['sg; rm -rf /', '$(id)', '--reference', 'sg\nMAP_REGIONS=x', 'SG', 'nowhere']) {
        fs.rmSync(envFile, { force: true });
        const r = check(bad);
        assert.notEqual(r.status, 0, bad);
        assert.match(r.stderr, /Valid ids: sg my-peninsular my-east au-vic au-nsw au-qld au-wa/);
        assert.equal(fs.existsSync(envFile), false, bad);
    }
    assert.equal(w.run('bash tools/maps/fetch-extract.sh sg nowhere').status, 2);
    const yml = fs.readFileSync(path.join(w.repo, 'tools/maps/build-maps.yml'), 'utf8');
    assert.deepEqual(yml.split('\n').filter((l) => l.includes('github.event.inputs')).map((l) => l.trim()),
        // the check step (both inputs) and the issue job, all as env
        ['REGIONS: ${{ github.event.inputs.regions }}', 'ACCEPT: ${{ github.event.inputs.accept }}', 'REGIONS: ${{ github.event.inputs.regions }}']);
});

/** The "Publish to maps-v1 release" step of the workflow, as the runner would run it. */
function publishStep(w) {
    const yml = fs.readFileSync(path.join(w.repo, 'tools/maps/build-maps.yml'), 'utf8');
    const block = /- name: Publish to maps-v1 release[\s\S]*?\n        run: \|\n((?: {10}.*\n|\n)+)/.exec(yml)[1];
    fs.writeFileSync(path.join(w.state, 'step.sh'), block.replace(/^ {10}/gm, ''));
    return `bash --noprofile --norc -eo pipefail '${path.join(w.state, 'step.sh')}'`;
}

/** A published release and a run that rebuilt sg and my-east from changed data. */
function rebuilt() {
    const w = world();
    w.publish();
    assert.equal(w.run('bash tools/maps/fetch-published.sh').status, 0);
    assert.equal(w.run('bash tools/maps/fetch-extract.sh sg my-east').status, 0);
    for (const id of ['sg', 'my-east']) {
        fs.appendFileSync(path.join(w.repo, `tools/maps/.cache/osm-${id}/sel.opl`),
            'w950 v1 Thighway=primary,maxspeed=70 Nn9001x103.7300000y1.3600000,n9002x103.7400000y1.3600000\n');
    }
    const r = w.run('node tools/maps/build-pack.mjs --reference tools/maps/reference sg my-east');
    assert.equal(r.status, 0, r.stdout + r.stderr);
    return w;
}

const publishers = {
    'publish-maps.sh': (w, extra) => w.run('bash tools/maps/publish-maps.sh', extra, 'maps-v1\n'),
    'the workflow': (w, extra) => w.run(publishStep(w), { GITHUB_REPOSITORY: 'tcmean/zker-hub-link-maps', ...extra }),
};

for (const [name, publish] of Object.entries(publishers)) {
    test(`${name}: a release that agrees with the manifest is published`, () => {
        const w = rebuilt();
        const r = publish(w);
        assert.equal(r.status, 0, r.stdout + r.stderr);
        assert.equal(w.uploads().length, 3);
    });

    test(`${name}: a zip of the right size but not the one in the manifest is reported, and the others are published (R49)`, () => {
        const w = rebuilt();
        const file = path.join(w.published, 'au-wa.zip');
        const bytes = fs.readFileSync(file);
        bytes[bytes.length - 1] ^= 1;
        fs.writeFileSync(file, bytes);
        const report = path.join(w.state, 'report.jsonl');
        const r = publish(w, { MAPS_REPORT: report });
        assert.notEqual(r.status, 0, r.stdout + r.stderr);
        assert.match(r.stderr, /^au-wa: release check: au-wa\.zip on the release is not the one in manifest\.json/m);
        assert.ok(r.stderr.includes(gitHub('au-wa')), r.stderr);
        assert.equal(w.uploads().length, 3);
        const lines = fs.readFileSync(report, 'utf8').trim().split('\n').map((l) => JSON.parse(l));
        assert.deepEqual(lines.flatMap((l) => l.published || []), ['sg', 'my-east']);
    });

    test(`${name}: no checksum from GitHub is a failure that says so (R49)`, () => {
        const w = rebuilt();
        const r = publish(w, { FAKE_NO_DIGEST: '1' });
        assert.notEqual(r.status, 0, r.stdout + r.stderr);
        assert.match(r.stderr, /GitHub gives no checksum for au-wa\.zip/);
    });

    test(`${name}: a refused upload names every region that was to be published (R49)`, () => {
        const w = rebuilt();
        const r = publish(w, { FAKE_UPLOAD_REFUSED: '1' });
        assert.notEqual(r.status, 0, r.stdout + r.stderr);
        assert.match(r.stderr, /^sg: release check: .*not published/m);
        assert.match(r.stderr, /^my-east: release check: .*not published/m);
        assert.ok(r.stderr.includes(gitHub('sg my-east')), r.stderr);
    });

    test(`${name}: a manifest left behind its zips is a failure that names the regions (R43)`, () => {
        const w = rebuilt();
        const r = publish(w, { FAKE_UPLOAD_FAILS: 'manifest.json' });
        assert.notEqual(r.status, 0, r.stdout + r.stderr);
        assert.match(r.stderr, /^sg: release check: /m);
        assert.match(r.stderr, /^my-east: release check: /m);
        assert.ok(r.stderr.includes(gitHub('sg my-east')), r.stderr);
        assert.deepEqual(commandsIn(r.stderr), restart('sg my-east'));
    });
}

for (const [name, publish] of Object.entries(publishers)) {
    test(`${name}: a refused upload of the source lists warns and fails no map (R54)`, () => {
        const w = rebuilt();
        const summary = path.join(w.state, 'lists.md');
        const r = publish(w, { FAKE_UPLOAD_FAILS: 'last-good-sources.json.gz', GITHUB_STEP_SUMMARY: summary });
        assert.equal(r.status, 0, r.stdout + r.stderr);
        assert.equal(w.uploads().length, 3);
        assert.match(r.stdout + r.stderr, /WARNING.*last good source lists could not be uploaded; the maps are published/);
    });

    test(`${name}: the source lists are not uploaded when a map upload failed (R54)`, () => {
        const w = rebuilt();
        const before = w.uploads().length;
        publish(w, { FAKE_UPLOAD_FAILS: 'manifest.json' });
        assert.equal(w.uploads().slice(before).filter((l) => l.includes('last-good')).length, 0);
    });
}

test('the published source lists are fetched with the packs', () => {
    const w = rebuilt();
    assert.match(fs.readFileSync(path.join(w.state, 'gh'), 'utf8'), /release download .*-p last-good-sources\.json\.gz/);
});

for (const fault of ['404', 'cut', 'half']) {
    test(`the list asset ${fault === '404' ? 'answering 404' : fault === 'cut' ? 'cut short' : 'half uploaded'}: the packs are fetched, the seed is used, nothing stops (R57b)`, () => {
        const w = rebuilt();
        const summary = path.join(w.state, 'fetch.md');
        const env = { FAKE_LISTS: fault, GITHUB_STEP_SUMMARY: summary };
        const fetched = w.run('bash tools/maps/fetch-published.sh', env);
        assert.equal(fetched.status, 0, fetched.stdout + fetched.stderr);
        assert.ok(fs.existsSync(path.join(w.repo, 'tools/maps/reference/manifest.json')));
        const r = w.run('node tools/maps/build-pack.mjs --reference tools/maps/reference sg', env);
        assert.equal(r.status, 0, r.stdout + r.stderr);
        assert.match(fs.readFileSync(summary, 'utf8'), /last-good-sources\.json\.gz .*the lists in the repository are used/);
        assert.doesNotMatch(fetched.stdout + fetched.stderr, /manifest/);
    });
}

test('accept: known ids only, handed on for a run started by hand, ignored on a schedule (R50)', () => {
    const w = world();
    const envFile = path.join(w.state, 'env');
    const check = (ACCEPT, GITHUB_EVENT_NAME) => {
        fs.rmSync(envFile, { force: true });
        return w.run('node tools/maps/failures.mjs regions', { REGIONS: '', ACCEPT, GITHUB_EVENT_NAME, GITHUB_ENV: envFile });
    };
    assert.equal(check(' sg my-east ', 'workflow_dispatch').status, 0);
    assert.match(fs.readFileSync(envFile, 'utf8'), /^MAP_ACCEPT=sg my-east$/m);
    assert.equal(check('sg', 'schedule').status, 0);
    assert.match(fs.readFileSync(envFile, 'utf8'), /^MAP_ACCEPT=$/m);
    assert.notEqual(check('sg; rm -rf /', 'workflow_dispatch').status, 0);
    assert.equal(fs.existsSync(envFile), false);
});

/** A step of the workflow: its "if" line and the command it runs. */
function step(w, name) {
    const yml = fs.readFileSync(path.join(w.repo, 'tools/maps/build-maps.yml'), 'utf8');
    const block = yml.split(/\n {6}- /).find((b) => b.startsWith(`name: ${name}\n`));
    return { if: /\n {8}if: (.*)/.exec(block)?.[1], run: /\n {8}run: (.*)/.exec(block)[1] };
}

test('the workflow hands the accepted regions to the build (R50)', () => {
    const w = world();
    const bin = tmp();
    fs.writeFileSync(path.join(bin, 'node'), '#!/usr/bin/env bash\nprintf "%s\\n" "$@"\n', { mode: 0o755 });
    const r = w.run(step(w, 'Build region packs and manifest.json').run, { PATH: `${bin}:${process.env.PATH}`, MAP_ACCEPT: 'sg my-east', MAP_REGIONS: 'sg' });
    assert.match(r.stdout, /^--accept\nsg my-east$/m, r.stdout + r.stderr);
});

test('the workflow lists on the summary what a failed or cancelled run did not publish (R49)', () => {
    const w = world();
    const report = path.join(w.state, 'report.jsonl');
    fs.writeFileSync(report, JSON.stringify({ published: ['sg'] }) + '\n');
    const s = step(w, 'List what was not published');
    assert.match(s.if, /\(failure\(\) \|\| cancelled\(\)\)/);
    const r = w.run(s.run, { MAP_REGIONS: 'sg my-east', MAPS_REPORT: report, GITHUB_STEP_SUMMARY: w.summary });
    assert.equal(r.status, 0, r.stderr);
    assert.match(fs.readFileSync(w.summary, 'utf8'), /^Not published in this run: my-east$/m);
});

// The four regions of group 1 (more-regions N13), on a release that has the seven of today
const NEW = ['au-sa', 'au-tas', 'au-nt', 'nz'];
/** The regions of Europe A (N17) and the UAE (N27), never published here. */
const EUROPE = ['nl-north', 'nl-overijssel', 'nl-gelderland', 'nl-north-holland', 'nl-south-holland', 'nl-south', 'dk-west', 'dk-east', 'no-vest', 'no-ost', 'no-north', 'se-skane', 'se-gotaland-west', 'se-gotaland-east', 'se-svealand-east', 'se-svealand-west', 'se-norrland', 'ae'];
const regionsOf = (w) => JSON.parse(fs.readFileSync(path.join(w.repo, 'tools/maps/regions.json'), 'utf8')).regions;

/** What the fake osmium cuts for a new region: a road at each must-have place, with a limit unless `bare`, and a camera. */
function plant(w, id, { bare = false, camera = true, at } = {}) {
    const reg = regionsOf(w).find((r) => r.id === id);
    assert.ok(reg, `${id} is not in regions.json`);
    const [south, west] = reg.bounds;
    const roads = reg.mustHave.map((m, i) => way(3000 + i, bare && !i ? 'highway=primary' : 'highway=primary,maxspeed=100',
        [[m.at[0], m.at[1] - 0.001], m.at, [m.at[0], m.at[1] + 0.001]]));
    const cam = at || [south + 0.5, west + 0.5];
    const dir = path.join(w.source, 'osm-' + id);
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(path.join(dir, 'sel.opl'), [...(camera ? [node(7, ...cam, 'highway=speed_camera')] : []), ...roads].join('\n') + '\n');
}

/** A published release of the seven, and the workflow's steps over `ids` with `extra` in the environment. */
function group(plants = {}) {
    const w = world();
    w.publish();
    for (const id of NEW) plant(w, id, plants[id]);
    w.report = path.join(w.state, 'report.jsonl');
    w.release = () => w.json('manifest.json', w.published);
    w.workflow = (ids, extra = {}, accept = '') => {
        const env = { MAPS_REPORT: w.report, GITHUB_REPOSITORY: 'tcmean/zker-hub-link-maps', ...extra };
        fs.rmSync(path.join(w.repo, 'tools/maps/.cache'), { recursive: true, force: true });
        fs.rmSync(path.join(w.repo, 'tools/maps/dist'), { recursive: true, force: true });
        const out = [w.run(`bash tools/maps/fetch-published.sh ${ids}`, env), w.run(`bash tools/maps/fetch-extract.sh ${ids}`, env),
            w.run(`node tools/maps/build-pack.mjs --reference tools/maps/reference --accept "${accept}" ${ids}`, env)];
        out.push(w.run(publishStep(w), env));
        return { status: out.some((r) => r.status !== 0) ? 1 : 0, extract: out[1], build: out[2], said: out.map((r) => r.stdout + r.stderr).join('') };
    };
    return w;
}
const oldPacks = (w) => ({
    entries: w.release().packs.filter((p) => IDS.includes(p.id)).map((p) => JSON.stringify(p)),
    zips: IDS.map((id) => fs.readFileSync(path.join(w.published, `${id}.zip`)).toString('base64')),
});

test('N13: a run of the four new ids publishes four zips and eleven entries; the seven old ones do not change', () => {
    const w = group();
    const before = oldPacks(w);
    const r = w.workflow(NEW.join(' '));
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.release().packs.map((p) => p.id), [...IDS, ...NEW]);
    for (const id of NEW) assert.ok(fs.existsSync(path.join(w.published, `${id}.zip`)), id);
    assert.deepEqual(oldPacks(w), before);
});

test('N13: a run of one new id gives eight entries; the other three are not missing or failed', () => {
    const w = group();
    const r = w.workflow('nz');
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.release().packs.map((p) => p.id), [...IDS, 'nz']);
    const listed = w.run('node tools/maps/failures.mjs unpublished nz', { MAPS_REPORT: w.report });
    assert.equal(listed.stdout + listed.stderr, '');
    assert.doesNotMatch(r.said, /au-sa|au-tas|au-nt/);
});

const faults = {
    download: { id: 'nz', env: { FAKE_CURL_BLOCK: 'new-zealand' }, step: /^nz: download: /m },
    outline: { id: 'au-tas', env: { FAKE_OSMIUM: 'au-tas' }, step: /^au-tas: error: .*broken input for au-tas/m },
    'must-have': { id: 'au-nt', plants: { 'au-nt': { bare: true } }, step: /^au-nt: first pack check: no limit at /m },
};
for (const [kind, fault] of Object.entries(faults)) {
    test(`N13: a new region that fails (${kind}) is left out, the other three are published, the issue says how to restart it`, () => {
        const w = group(fault.plants);
        const before = oldPacks(w);
        const r = w.workflow(NEW.join(' '), fault.env);
        assert.equal(r.status, 1, r.said);
        assert.match(r.build.stderr, fault.step);
        assert.deepEqual(w.release().packs.map((p) => p.id), [...IDS, ...NEW.filter((i) => i !== fault.id)]);
        assert.deepEqual(oldPacks(w), before);
        assert.doesNotMatch(r.said, /Users keep the current version/);
        assert.match(r.build.stderr, /There is no published version of it yet/);
        const issue = w.run(`node tools/maps/issue.mjs`, { RESULT: 'failure', REGIONS: NEW.join(' '), REPORT: fs.readFileSync(w.report, 'utf8'),
            RUN_URL: 'u', GITHUB_REPOSITORY: 'o/m', GITHUB_REPOSITORY_OWNER: 'o' });
        assert.equal(issue.status, 0, issue.stdout + issue.stderr);
        const body = fs.readFileSync(path.join(w.state, 'issue.md'), 'utf8');
        assert.ok(body.includes(`bash tools/maps/fetch-extract.sh ${fault.id}`), body);
        assert.ok(body.includes(`${fault.id}: There is no published version yet.`), body);
        if (kind === 'must-have') assert.match(body, /run again with accept: au-nt\./);
    });
}

test('N13: a first pack with a must-have place without a limit is published when accepted by hand', () => {
    const w = group({ 'au-nt': { bare: true } });
    const r = w.workflow('au-nt', {}, 'au-nt');
    assert.equal(r.status, 0, r.said);
    assert.equal(w.release().packs.length, 8);
});

test('N13: an old id run while the new ones were never published says nothing about them', () => {
    const w = group();
    const r = w.workflow('sg');
    assert.equal(r.status, 0, r.said);
    assert.deepEqual(w.release().packs.map((p) => p.id), IDS);
    assert.doesNotMatch(r.said, /au-sa|au-tas|au-nt|\bnz\b/);
});

const stale = (w) => {
    const env = path.join(w.state, 'env');
    fs.rmSync(env, { force: true });
    const r = w.run('node tools/maps/failures.mjs stale', { MAPS_TODAY: '2026-12-23', GITHUB_ENV: env, GITHUB_OUTPUT: env });
    assert.equal(r.status, 0, r.stderr);
    return fs.readFileSync(env, 'utf8');
};

test('N13: the monthly run counts a never published region as old; all published and recent builds nothing', () => {
    const w = group();
    assert.equal(stale(w), `MAP_REGIONS=${[...NEW, ...EUROPE].join(' ')}\n`);
    assert.equal(w.workflow(NEW.join(' ')).status, 0);
    assert.equal(stale(w), `MAP_REGIONS=${EUROPE.join(' ')}\n`);
    // Europe published too, as recent
    const m = w.release();
    const last = m.packs.find((p) => p.id === 'nz');
    for (const id of EUROPE) {
        m.packs.push({ ...last, id });
        fs.copyFileSync(path.join(w.published, 'nz.zip'), path.join(w.published, `${id}.zip`));
    }
    fs.writeFileSync(path.join(w.published, 'manifest.json'), JSON.stringify(m));
    assert.equal(stale(w), 'none=true\n');
});

test('N13: a blank input means all regions', () => {
    const w = group();
    const r = w.run('bash tools/maps/fetch-extract.sh');
    assert.equal(r.status, 0, r.stderr);
    assert.deepEqual([...r.stdout.matchAll(/^=== Extracting (\S+) ===$/gm)].map((m) => m[1]), [...IDS, ...NEW, ...EUROPE]);
    const listed = w.run('node tools/maps/failures.mjs unpublished', { MAPS_REPORT: w.report });
    assert.match(listed.stderr, new RegExp(`^Not published in this run: ${[...IDS, ...NEW, ...EUROPE].join(' ')}$`, 'm'));
});

test('N13: a new region without cameras is published in format 3; with cameras that cannot be used it is held back', () => {
    const w = group({ 'au-sa': { camera: false }, 'au-tas': { at: [10, 10] } });
    const r = w.workflow('au-sa au-tas');
    assert.equal(r.status, 1, r.said);
    assert.equal(w.release().packs.find((p) => p.id === 'au-sa').camerasFormat, 3);
    assert.equal(w.release().packs.find((p) => p.id === 'au-tas'), undefined);
    assert.match(r.build.stderr, /^au-tas: error: .*no place in its region.*no last good list/m);
});

test('N13: the second run of a new region is compared with its first pack', () => {
    const w = group();
    assert.equal(w.workflow('nz').status, 0);
    const first = w.release().packs.find((p) => p.id === 'nz');
    plant(w, 'nz', { bare: true });
    const r = w.workflow('nz');
    assert.equal(r.status, 1, r.said);
    assert.match(r.build.stderr, /^nz: limit check: .*against the last published pack/m);
    assert.deepEqual(w.release().packs.find((p) => p.id === 'nz'), first);
});

/**
 * A pretend New Zealand extract, cut by the real osmium: a main island with its border in the box, and another beyond 180
 * degrees with its own land, border, road, camera and town.
 */
function pretendNz(w) {
    const reg = regionsOf(w).find((r) => r.id === 'nz');
    assert.ok(reg, 'nz is not in regions.json');
    const nodes = [];
    const ways = [];
    const n = (lat, lon, tags = '') => {
        nodes.push(`n${nodes.length + 1} v1 ${tags ? 'T' + tags + ' ' : ''}x${lon} y${lat}`);
        return `n${nodes.length}`;
    };
    const line = (tags, pts, closed) => {
        const refs = pts.map((p) => n(...p));
        ways.push(`w${ways.length + 1} v1 T${tags} N${[...refs, ...(closed ? refs.slice(0, 1) : [])].join(',')}`);
        return ways.length;
    };
    // land on the left of a coastline, so anticlockwise
    const ring = (s, w_, n_, e) => [[s, w_], [s, e], [n_, e], [n_, w_]];
    const borders = [];
    for (const [lat, lon] of [[-41, 173], [-44, -176.5]]) {
        line('natural=coastline', ring(lat - 0.5, lon - 0.5, lat + 0.5, lon + 0.5), true);
        borders.push(line('boundary=administrative', ring(lat - 0.7, lon - 0.7, lat + 0.7, lon + 0.7), true));
        n(lat, lon, 'highway=speed_camera');
        n(lat + 0.1, lon, 'place=town,name=Town');
    }
    for (const m of [...reg.mustHave.map((x) => x.at), [-44, -176.4]]) line('highway=primary,maxspeed=100', [[m[0], m[1] - 0.001], m, [m[0], m[1] + 0.001]]);
    const relation = `r1 v1 Tboundary=administrative,ISO3166-1=NZ M${borders.map((b) => `w${b}@outer`).join(',')}`;
    const opl = path.join(w.state, 'nz.opl');
    fs.writeFileSync(opl, [...nodes, ...ways, relation].join('\n') + '\n');
    const pbf = path.join(w.state, 'nz.osm.pbf');
    execFileSync('osmium', ['cat', opl, '-o', pbf, '--output-header=osmosis_replication_timestamp=2026-12-20T00:00:00Z']);
    return { reg, pbf };
}

test('N13: an extract with land and border on both sides of 180 degrees gives a pack with nothing outside its box', () => {
    const w = world();
    const { reg, pbf } = pretendNz(w);
    fs.rmSync(path.join(w.bin, 'osmium'));
    const cut = w.run('bash tools/maps/fetch-extract.sh nz', { FAKE_PBF: pbf });
    assert.equal(cut.status, 0, cut.stdout + cut.stderr);
    const r = w.build(['nz']);
    assert.equal(r.status, 0, r.stdout + r.stderr);
    const part = (name) => execFileSync('unzip', ['-p', path.join(w.dist, 'nz.zip'), name]);
    const inside = (box, pts, what) => {
        const [south, west, north, east] = box;
        const out = pts.filter(([la, lo]) => !(la >= south && la <= north && lo >= west && lo <= east));
        assert.deepEqual(out.slice(0, 3), [], what);
        assert.ok(pts.length, `${what}: nothing there`);
    };
    const bg = decodeBackground(part('mapbg.bin'));
    inside(reg.bgBox, bg.layers.find((x) => x.kind === 1 && x.tier === 0).rings.flat(), 'mapbg land');
    // no land border: nothing is drawn, whatever areas the relation holds
    assert.equal(bg.layers.filter((x) => x.kind === 2).flatMap((x) => x.rings).length, 0);
    inside(reg.bgBox, bg.names.map((x) => [x.lat, x.lon]), 'mapbg names');
    const roads = [];
    eachRecord(part('limits.bin'), (limit, my, pts) => roads.push(...pts.map(([a, o]) => [a / 1e6, o / 1e6])));
    inside(reg.bounds, roads, 'limits.bin');
    inside(reg.bounds, decodeCameras(part('cameras.bin')).records.map((c) => [c.lat, c.lon]), 'cameras.bin');
    const meta = JSON.parse(part('pack.json'));
    for (const key of ['coreBounds', 'bounds', 'coarseBox', 'fineBox']) assert.ok(Math.abs(meta[key][1]) <= 180 && meta[key][1] < meta[key][3], key);
    inside(reg.bounds, meta.landmarks.map((l) => [l.lat, l.lon]), 'landmarks');
});
