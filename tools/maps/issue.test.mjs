// The GitHub issue of a failed or warning map run (DECISIONS R45). gh is a fake that keeps issues in a file.
// Run: node --test tools/maps/issue.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { root, tmp } from './test-fixtures.mjs';

const script = path.join(root, 'tools/maps/issue.mjs');
const failures = path.join(root, 'tools/maps/failures.mjs');
const IDS = ['sg', 'my-peninsular', 'my-east', 'au-vic', 'au-nsw', 'au-qld', 'au-wa', 'au-sa', 'au-tas', 'au-nt', 'nz',
    'nl-north', 'nl-overijssel', 'nl-gelderland', 'nl-north-holland', 'nl-south-holland', 'nl-south', 'dk-west', 'dk-east', 'no-vest', 'no-ost', 'no-north', 'se-skane', 'se-gotaland-west', 'se-gotaland-east', 'se-svealand-east', 'se-svealand-west', 'se-norrland', 'ae'];
const RUN = 'https://github.com/tcmean/zker-hub-link-maps/actions/runs/1';

const FAKE_GH = `#!${process.execPath}
const fs = require('fs'), path = require('path');
const file = path.join(__dirname, 'state.json');
const s = JSON.parse(fs.readFileSync(file));
const a = process.argv.slice(2);
const flag = (n) => (a.includes(n) ? a[a.indexOf(n) + 1] : undefined);
s.calls.push(a.join(' '));
const save = () => fs.writeFileSync(file, JSON.stringify(s));
const refuse = (why) => { save(); console.error(why); process.exit(1); };
if (process.env.FAKE_GH === 'down') refuse('error connecting to api.github.com');
const [what, verb, number] = a;
const issue = s.issues.find((i) => String(i.number) === number);
const body = () => flag('--body') ?? fs.readFileSync(flag('--body-file'), 'utf8');
if (what === 'label' && verb === 'list') { if (s.labels.length) console.log(JSON.stringify(s.labels.map((name) => ({ name })))); }
else if (what === 'label' && verb === 'create') { if (s.labels.includes(number)) refuse('label already exists'); s.labels.push(number); }
else if (what === 'issue' && verb === 'list') {
    const found = s.issues.filter((i) => i.open && i.labels.includes(flag('--label')));
    console.log(flag('--jq') ? String(found[0]?.number ?? '') : JSON.stringify(found));
}
else if (what === 'issue' && verb === 'create') {
    if (!s.labels.includes(flag('--label'))) refuse('could not add label: not found');
    if (flag('--assignee') && process.env.FAKE_GH === 'no-assignee') refuse('could not assign user');
    s.issues.push({ number: s.issues.length + 1, open: true, title: flag('--title'), body: body(), labels: [flag('--label')], assignee: flag('--assignee'), comments: [] });
} else if (what === 'issue' && verb === 'comment') issue.comments.push(body());
else if (what === 'issue' && verb === 'view') console.log(flag('--jq') === '.body' ? issue.body : issue.comments.at(-1) ?? issue.body);
else if (what === 'issue' && verb === 'edit') { if (flag('--title')) issue.title = flag('--title'); if (flag('--body-file') || flag('--body')) issue.body = body(); }
else if (what === 'issue' && verb === 'close') issue.open = false;
else if (what === 'api') console.log(JSON.stringify(s.release.assets));
else if (what === 'release' && verb === 'download') fs.writeFileSync(flag('-O'), JSON.stringify(s.release.manifest));
else refuse('unexpected: ' + a.join(' '));
save();
`;

/** A repository with its issues; run() is one finished map run followed by the issue job. */
function repo() {
    const bin = tmp();
    const state = path.join(bin, 'state.json');
    // the release as gh shows it: manifest.json and the zips' checksums; stale(ids) makes those zips another build than the manifest's
    const release = (changed = []) => ({
        manifest: { packs: IDS.map((id) => ({ id, dataDate: 20261231, downloadBytes: 1, sha256: 'aa' })) },
        assets: IDS.map((id) => ({ name: `${id}.zip`, size: 1, digest: changed.includes(id) ? 'sha256:bb' : 'sha256:aa' })),
    });
    fs.writeFileSync(state, JSON.stringify({ issues: [], labels: [], calls: [], release: release() }));
    const stale = (...ids) => fs.writeFileSync(state, JSON.stringify({ ...read(), release: release(ids) }));
    fs.writeFileSync(path.join(bin, 'gh'), FAKE_GH, { mode: 0o755 });
    const read = () => JSON.parse(fs.readFileSync(state));
    const run = ({ result = 'success', regions = '', report = '', extra = {} } = {}) => spawnSync(process.execPath, [script], {
        encoding: 'utf8',
        env: {
            ...process.env, PATH: `${bin}:${process.env.PATH}`, RESULT: result, REGIONS: regions, REPORT: report,
            RUN_URL: RUN, GITHUB_REPOSITORY_OWNER: 'owner', GITHUB_REPOSITORY: 'owner/maps', ...extra,
        },
    });
    return { bin, run, read, stale, issues: () => read().issues };
}

const failed = (id, message = 'osmium: broken input', type = 'other') => JSON.stringify({ failed: [{ id, type, message }] });
const report = (...lines) => lines.join('\n');
const published = (...ids) => JSON.stringify({ published: ids });
/** A failed run: ids failed, every other region it was meant to publish was published (or what `done` says). */
const fails = (ids, { regions = '', done, ...more } = {}) => ({
    result: 'failure', regions,
    report: report(...ids.map((id) => failed(id)), published(...(done ?? (regions ? regions.split(' ') : IDS).filter((i) => !ids.includes(i))))),
    ...more,
});
const warning = (id) => JSON.stringify({ warning: { id, text: 'a fallback Singapore outline was used (step 3): open ring. The region was built.' } });
const ok = (r) => assert.equal(r.status, 0, r.stdout + r.stderr);

test('a first failure opens one assigned issue with the reason, the advice and both restarts', () => {
    const g = repo();
    ok(g.run(fails(['sg', 'my-peninsular'])));
    const [issue, more] = g.issues();
    assert.equal(more, undefined);
    assert.equal(issue.title, 'Map build failed: sg, my-peninsular');
    assert.equal(issue.assignee, 'owner');
    assert.deepEqual(issue.labels, ['map-build']);
    for (const part of ['Users keep the current version', 'osmium: broken input', 'Read the reason and the log', 'regions: `sg my-peninsular`',
        'bash tools/maps/fetch-extract.sh sg my-peninsular', RUN]) assert.ok(issue.body.includes(part), part);
});

test('a second failure comments on the open issue', () => {
    const g = repo();
    ok(g.run(fails(['sg'])));
    ok(g.run(fails(['au-wa'], { regions: 'au-wa' })));
    assert.equal(g.issues().length, 1);
    const [issue] = g.issues();
    assert.equal(issue.title, 'Map build failed: sg, au-wa');
    assert.equal(issue.comments.length, 1);
    assert.ok(issue.comments[0].includes('au-wa'));
    assert.equal(g.read().labels.length, 1);
});

test('a full run that passes comments and closes; a run with nothing to say does nothing', () => {
    const g = repo();
    ok(g.run());
    assert.equal(g.issues().length, 0);
    ok(g.run(fails(['sg'])));
    ok(g.run());
    const [issue] = g.issues();
    assert.equal(issue.open, false);
    assert.ok(issue.comments.at(-1).includes(RUN));
});

test('a one-region restart closes only when no other region is still failing', () => {
    const g = repo();
    ok(g.run(fails(['sg', 'my-peninsular'])));
    ok(g.run({ regions: 'sg' }));
    let [issue] = g.issues();
    assert.equal(issue.open, true);
    assert.equal(issue.title, 'Map build failed: my-peninsular');
    assert.match(issue.comments.at(-1), /Still failing: my-peninsular/);
    assert.ok(issue.comments.at(-1).includes('bash tools/maps/fetch-extract.sh my-peninsular'));
    ok(g.run({ regions: 'au-wa' }));
    assert.equal(g.issues()[0].open, true);
    ok(g.run({ regions: 'my-peninsular' }));
    [issue] = g.issues();
    assert.equal(issue.open, false);
});

test('a failed run that published other regions clears those; one that published nothing clears none', () => {
    const g = repo();
    ok(g.run(fails(['sg', 'au-wa'])));
    ok(g.run(fails(['au-vic'], { regions: 'au-vic' })));
    assert.equal(g.issues()[0].title, 'Map build failed: sg, au-vic, au-wa');
    ok(g.run(fails(['au-vic'])));
    assert.equal(g.issues()[0].title, 'Map build failed: au-vic');
});

test('a run that died before it said why gets a plain text with the link, and a later good run closes it', () => {
    const g = repo();
    ok(g.run({ result: 'failure' }));
    const [issue] = g.issues();
    assert.equal(issue.title, `Map build failed: ${IDS.join(', ')}`);
    assert.ok(issue.body.includes('stopped before it could say why'));
    assert.ok(issue.body.includes(RUN));
    ok(g.run());
    assert.equal(g.issues()[0].open, false);

    const h = repo();
    ok(h.run({ result: 'failure', regions: 'nonsense' }));
    assert.equal(h.issues()[0].title, 'Map build failed: the run');
    ok(h.run({ regions: 'sg' }));
    assert.equal(h.issues()[0].open, false);
});

test('a fallback outline opens a warning; the next clean run of that region closes it', () => {
    const g = repo();
    ok(g.run({ report: warning('sg') }));
    const [issue] = g.issues();
    assert.equal(issue.title, 'Map build warning: saved border used for sg');
    assert.ok(issue.body.includes('536780') && issue.body.includes('was built'), issue.body);
    ok(g.run({ regions: 'au-wa' }));
    assert.equal(g.issues()[0].open, true);
    ok(g.run());
    assert.equal(g.issues()[0].open, false);
});

test('a failure that passes on a fallback outline turns the issue into a warning', () => {
    const g = repo();
    ok(g.run(fails(['sg'])));
    ok(g.run({ report: warning('sg') }));
    const [issue] = g.issues();
    assert.equal(issue.open, true);
    assert.equal(issue.title, 'Map build warning: saved border used for sg');
});

const listText = 'Singapore speed cameras (data.gov.sg): 7 of 200 vanished; the list of 2024-06-06 was used. If the change is real, run again with accept: sg my-peninsular.';
const listLine = (id, text = listText) => JSON.stringify({ list: { id, text } });

test('a last good list used opens a warning naming the list; the next clean run closes it (R54)', () => {
    const g = repo();
    ok(g.run({ report: report(listLine('sg'), listLine('my-peninsular')) }));
    const [issue] = g.issues();
    assert.equal(issue.title, 'Map build warning: saved source list used for sg, my-peninsular');
    assert.ok(issue.body.includes(`sg, my-peninsular: ${listText}`), issue.body);
    assert.equal(issue.body.split(listText).length, 2, 'once, not once a region');
    assert.match(issue.body, /users have the new map/);
    assert.doesNotMatch(issue.body, /border/);
    ok(g.run({ regions: 'sg', report: published('sg') }));
    assert.equal(g.issues()[0].open, true);
    assert.equal(g.issues()[0].title, 'Map build warning: saved source list used for my-peninsular');
    ok(g.run({ regions: 'my-peninsular', report: published('my-peninsular') }));
    assert.equal(g.issues()[0].open, false);
});

test('two lists and a saved border in one run are all in the one issue (R54)', () => {
    const g = repo();
    const mobile = 'Singapore mobile camera sites (data.gov.sg): the new list is empty; the list of 2016-12-30 was used.';
    ok(g.run({ report: report(warning('sg'), listLine('sg'), listLine('sg', mobile)) }));
    const [issue] = g.issues();
    assert.equal(issue.title, 'Map build warning: saved border and saved source list used for sg');
    for (const text of [listText, mobile, 'fallback Singapore outline']) assert.ok(issue.body.includes(text), text);
});

test('a list warning of a region that was not published is only a failure (R54)', () => {
    const g = repo();
    ok(g.run({ result: 'failure', report: report(listLine('sg'), failed('sg', 'lost', 'check'), published(...IDS.slice(1))) }));
    assert.equal(g.issues()[0].title, 'Map build failed: sg');
    assert.doesNotMatch(g.issues()[0].body, /source list/);
});

test('a skipped build job touches nothing', () => {
    const g = repo();
    ok(g.run({ result: 'skipped' }));
    assert.deepEqual(g.read().calls, []);
});

test('cancelled between the zips and the manifest: the regions whose zips no longer match are named (R51)', () => {
    const g = repo();
    g.stale('sg', 'my-east');
    ok(g.run({ result: 'cancelled', regions: 'sg my-east' }));
    const [issue] = g.issues();
    assert.equal(issue.title, 'Map build failed: sg, my-east');
    assert.match(issue.body, /sg: release check: sg\.zip on the release is not the one in manifest\.json/);
    assert.match(issue.body, /sg, my-east: Its downloads fail their check until then\./);
});

test('cancelled before any upload: every wanted region is named (R51)', () => {
    const g = repo();
    ok(g.run({ result: 'cancelled' }));
    const [issue] = g.issues();
    assert.equal(issue.title, `Map build failed: ${IDS.join(', ')}`);
    assert.match(issue.body, /sg: not published: the run was cancelled or timed out/);
    assert.ok(issue.body.includes('Users keep the current version'));
});

test('cancelled with everything published: the release is read and no issue is opened (R51)', () => {
    const g = repo();
    ok(g.run({ result: 'cancelled', regions: 'sg', report: published('sg') }));
    assert.equal(g.issues().length, 0);
    assert.ok(g.read().calls.some((c) => c.startsWith('api repos/owner/maps/releases/tags/maps-v1')), g.read().calls.join('\n'));
});

test('cancelled with a stale zip the run did not want: that region is named (R51)', () => {
    const g = repo();
    g.stale('au-wa');
    ok(g.run({ result: 'cancelled', regions: 'sg', report: published('sg') }));
    assert.equal(g.issues()[0].title, 'Map build failed: au-wa');
});

test('a mistyped accept is named in the issue (R51)', () => {
    const file = path.join(tmp(), 'report.jsonl');
    const r = spawnSync(process.execPath, [failures, 'regions'],
        { encoding: 'utf8', env: { ...process.env, MAPS_REPORT: file, REGIONS: '', ACCEPT: 'sg my-esat', GITHUB_EVENT_NAME: 'workflow_dispatch', GITHUB_ENV: '' } });
    assert.equal(r.status, 2);
    const g = repo();
    ok(g.run({ result: 'failure', report: fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : '' }));
    assert.match(g.issues()[0].body, /the input accept was refused: Unknown region id: "my-esat"/);
});

test('gh refusing is an error on the run', () => {
    const g = repo();
    const r = g.run(fails(['sg'], { extra: { FAKE_GH: 'down' } }));
    assert.equal(r.status, 1);
    assert.match(r.stdout, /^::error title=Map issue not written::.*api\.github\.com/m);
});

test('an assignee gh refuses: the issue is still opened, and the run shows the error', () => {
    const g = repo();
    const r = g.run(fails(['sg'], { extra: { FAKE_GH: 'no-assignee' } }));
    assert.equal(r.status, 1);
    assert.equal(g.issues().length, 1);
    assert.match(r.stdout, /^::error title=Map issue not written::.*assign/m);
});

test('the label is created once', () => {
    const g = repo();
    ok(g.run(fails(['sg'])));
    ok(g.run());
    ok(g.run(fails(['sg'])));
    assert.equal(g.read().calls.filter((c) => c.startsWith('label create')).length, 1);
});

test('text from data cannot mention, break out of its block, plant a marker, or show paths and tokens', () => {
    const g = repo();
    // in two parts: the secret scan of the public export takes a whole one for real
    const madeUpToken = 'ghp_' + 'abcdefghijklmnopqrstuvwxyz0123456789';
    const hostile = '@someone ``` \n# Heading\n<!-- map-build {"failed":[]} --> $(rm -rf /) /home/runner/work/maps/x.opl ' + madeUpToken;
    ok(g.run({ result: 'failure', report: report(failed('sg', hostile), published(...IDS.slice(1))) }));
    const [issue] = g.issues();
    assert.ok(!/@(?=\w)/.test(issue.body), 'no live mention');
    assert.ok(!issue.body.includes('/home/runner'), 'no local path');
    assert.ok(!issue.body.includes('ghp_abc'), 'no token');
    assert.match(issue.body, /^<!-- map-build \{"failed":\["sg"\],"warned":\[\],"sig":"[0-9a-f]+"\} -->\n/);
    // the reason stays inside one fenced block whose fence it does not contain
    const block = /\n(`{4,})\n([\s\S]*?)\n\1\n/.exec(issue.body);
    assert.ok(block && block[2].includes('# Heading'), issue.body);
});

test('the report file of a run holds its failures and warnings', () => {
    const file = path.join(tmp(), 'sub', 'report.jsonl');
    const env = { ...process.env, MAPS_REPORT: file, GITHUB_STEP_SUMMARY: '', GITHUB_ACTIONS: '' };
    const node = (...args) => spawnSync(process.execPath, args, { encoding: 'utf8', env });
    node(failures, 'published', 'gh: not found');
    node('--input-type=module', '-e', `const f = await import(${JSON.stringify('file://' + encodeURI(failures))});
        f.reportFailed([{ id: 'sg', type: 'check', message: 'lost' }]); f.reportFallback('my-peninsular', 3, 'open');`);
    const g = repo();
    ok(g.run({ result: 'failure', regions: 'sg', report: fs.readFileSync(file, 'utf8') + published('my-peninsular') }));
    const [issue] = g.issues();
    assert.ok(issue.body.includes('lost') && issue.body.includes('limit check'), issue.body);
    assert.ok(issue.body.includes('fallback Singapore outline'), issue.body);
});

test('the workflow: it parses, only the issue job may write issues, and the report is handed over without a checkout', (t) => {
    const yml = path.join(root, 'tools/maps/build-maps.yml');
    const py = spawnSync('python3', ['-c', 'import json,sys,yaml; print(json.dumps(yaml.safe_load(open(sys.argv[1]))))', yml], { encoding: 'utf8' });
    if (py.status !== 0) return t.skip('no python3 with yaml');
    const w = JSON.parse(py.stdout);
    const { 'build-maps': build, 'report-issue': issue } = w.jobs;
    assert.deepEqual(w.permissions, { contents: 'read' });
    assert.deepEqual(w.concurrency, { group: 'map-build', 'cancel-in-progress': false });
    assert.equal(issue.concurrency, undefined);
    const inputs = (w.on || w[true]).workflow_dispatch.inputs;
    assert.deepEqual(Object.keys(inputs), ['regions', 'accept']);
    assert.deepEqual(build.permissions, { contents: 'write' });
    assert.deepEqual(issue.permissions, { contents: 'read', issues: 'write' });
    assert.equal(issue.needs, 'build-maps');
    assert.match(issue.if, /always\(\)/);
    assert.ok(issue.steps.every((s) => !s.uses || s.uses.startsWith('actions/')), 'no third-party action');
    assert.ok(!issue.steps.some((s) => /\$\{\{/.test(s.run || '')), 'no expression pasted into a shell line');

    const hand = build.steps.at(-1);
    assert.match(hand.if, /always\(\)/);
    const dir = tmp();
    const out = path.join(dir, 'out');
    fs.mkdirSync(path.join(dir, 'tools/maps/.cache'), { recursive: true });
    fs.writeFileSync(path.join(dir, 'tools/maps/.cache/report.jsonl'), failed('sg', 'EOF\n::x') + '\n');
    const r = spawnSync('bash', ['-eo', 'pipefail', '-c', hand.run], { cwd: dir, env: { ...process.env, GITHUB_OUTPUT: out } });
    assert.equal(r.status, 0, String(r.stderr));
    const lines = fs.readFileSync(out, 'utf8').trim().split('\n');
    assert.equal(lines[0], `report<<${lines.at(-1)}`);
    assert.equal(lines[1], failed('sg', 'EOF\n::x'));
    // nothing to hand over: a run that died before the checkout
    assert.equal(spawnSync('bash', ['-eo', 'pipefail', '-c', hand.run], { cwd: tmp(), env: { ...process.env, GITHUB_OUTPUT: out } }).status, 0);
});

test('sg held back and the upload of the others refused: all are named, and a restart of sg leaves the others open (R49)', () => {
    const g = repo();
    ok(g.run(fails(['sg'], { done: [] })));
    assert.equal(g.issues()[0].title, `Map build failed: ${IDS.join(', ')}`);
    assert.match(g.issues()[0].body, /my-east: .*not published/);
    ok(g.run({ regions: 'sg' }));
    assert.equal(g.issues()[0].title, `Map build failed: ${IDS.slice(1).join(', ')}`);
    assert.equal(g.issues()[0].open, true);
});

test('a region has one state: a fallback outline on a region that was not published is only a failure (R49)', () => {
    const g = repo();
    ok(g.run({ result: 'failure', report: report(warning('sg'), failed('sg', 'lost', 'check'), published(...IDS.slice(1))) }));
    const [issue] = g.issues();
    assert.ok(!issue.body.includes('users have the new map'), issue.body);
    assert.match(issue.body, /^<!-- map-build \{"failed":\["sg"\],"warned":\[\],"sig":"[0-9a-f]+"\} -->\n/);
    assert.match(issue.body, /run again with accept: sg/);
});

test('each region is told what its own users have meanwhile', () => {
    const g = repo();
    const stale = JSON.stringify({ failed: [{ id: 'au-wa', type: 'release', message: 'au-wa.zip differs', meanwhile: 'Its downloads fail their check until then.' }] });
    ok(g.run({ result: 'failure', report: report(failed('sg'), stale, published(...IDS.filter((i) => i !== 'sg' && i !== 'au-wa'))) }));
    const [issue] = g.issues();
    assert.match(issue.body, /sg: Users keep the current version\./);
    assert.match(issue.body, /au-wa: Its downloads fail their check until then\./);
});

/** The last step of the issue job (R55): what it runs when the job could not write the issue itself. */
function lastStep() {
    const job = fs.readFileSync(path.join(root, 'tools/maps/build-maps.yml'), 'utf8').split('\n  report-issue:\n')[1];
    const block = job.split(/\n {6}- /).at(-1);
    const run = /\n {8}run: \|\n((?: {10}.*(?:\n|$)|\n)+)/.exec(block)?.[1].replace(/^ {10}/gm, '');
    return { block, run, if: /\n {8}if: \$\{\{ (.*) \}\}/.exec(block)?.[1] };
}

function stopped(g, extra = {}) {
    const step = lastStep();
    assert.doesNotMatch(step.run, /\bnode\b|tools\//, 'needs no checkout and no node');
    return spawnSync('bash', ['-e', '-c', step.run], {
        cwd: tmp(), encoding: 'utf8',
        env: { ...process.env, PATH: `${g.bin}:${process.env.PATH}`, GITHUB_REPOSITORY: 'owner/maps', GITHUB_REPOSITORY_OWNER: 'owner', RUN_URL: RUN, ...extra },
    });
}

const STOPPED = /the run stopped before it could say why; read the log of the first red step/i;

test('the job that cannot fetch its files opens one issue, with the label it may have to make (R55)', () => {
    const g = repo();
    ok(stopped(g));
    const [issue] = g.issues();
    assert.equal(g.issues().length, 1);
    assert.deepEqual(issue.labels, ['map-build']);
    assert.equal(issue.assignee, 'owner');
    assert.match(issue.body, STOPPED);
    assert.ok(issue.body.includes(RUN));
    // the next run that works takes it over and closes it
    ok(g.run({ report: published(...IDS) }));
    assert.equal(g.issues().length, 1);
    assert.equal(g.issues()[0].open, false);
});

test('with an issue open it only comments on it (R55)', () => {
    const g = repo();
    ok(g.run(fails(['sg'])));
    ok(stopped(g));
    assert.equal(g.issues().length, 1);
    assert.match(g.issues()[0].comments.at(-1), STOPPED);
    assert.ok(g.issues()[0].comments.at(-1).includes(RUN));
});

test('gh failing there is an error on the run, and no assignee still gives the issue (R55)', () => {
    const down = repo();
    assert.notEqual(stopped(down, { FAKE_GH: 'down' }).status, 0);
    assert.equal(down.issues().length, 0);
    const g = repo();
    ok(stopped(g, { FAKE_GH: 'no-assignee' }));
    assert.equal(g.issues().length, 1);
});

test('it runs after a failed checkout, setup-node or issue.mjs, not after a normal end or a written issue (R55)', () => {
    const step = lastStep();
    assert.ok(step.if, 'the step has a condition');
    const runs = (failure, written) => Function('failure', 'steps', `return ${step.if}`)(() => failure, { issue: { outputs: { written } } });
    assert.equal(runs(true, undefined), true, 'a failed checkout or setup-node: issue.mjs never ran');
    assert.equal(runs(false, undefined), false, 'a normal end with nothing to say');
    assert.equal(runs(false, 'true'), false);
    assert.equal(runs(true, 'true'), false, 'issue.mjs wrote the issue and then showed an error');

    const output = (g, more) => {
        const file = path.join(tmp(), 'out');
        fs.writeFileSync(file, '');
        const r = g.run({ ...more, extra: { GITHUB_OUTPUT: file, ...more.extra } });
        return { r, written: fs.readFileSync(file, 'utf8') };
    };
    assert.equal(output(repo(), fails(['sg'])).written, 'written=true\n');
    assert.equal(output(repo(), { ...fails(['sg']), extra: { FAKE_GH: 'down' } }).written, '');
    assert.equal(output(repo(), { ...fails(['sg']), extra: { FAKE_GH: 'no-assignee' } }).written, 'written=true\n');
});

test('the issue about "the run" closes only when a run over all regions passes (R57f)', () => {
    const g = repo();
    ok(stopped(g));
    ok(g.run({ regions: 'sg', report: published('sg') }));
    assert.equal(g.issues()[0].open, true);
    assert.doesNotMatch(g.issues()[0].comments.at(-1), /\*\./);
    ok(g.run({ result: 'failure', regions: 'sg', report: report(failed('sg'), published()) }));
    ok(g.run({ regions: 'sg', report: published('sg') }));
    assert.equal(g.issues()[0].open, true, 'still, after the marker was rewritten');
    ok(g.run({ report: published(...IDS) }));
    assert.equal(g.issues()[0].open, false);
    assert.equal(g.issues().length, 1);
});

test('a list taken by accept, and the lists of a held region, are in the issue (R57a)', () => {
    const g = repo();
    const text = 'Singapore speed cameras (data.gov.sg): 12 of 20 vanished; the new list of 2024-06-06 was taken by accept.';
    ok(g.run({ regions: 'sg', report: report(JSON.stringify({ list: { id: 'sg', text, taken: true } }), published('sg')) }));
    const [issue] = g.issues();
    assert.equal(issue.title, 'Map build warning: accepted source list used for sg');
    assert.ok(issue.body.includes(`sg: ${text}`), issue.body);
    assert.doesNotMatch(issue.body, /A saved source list was used/);
    ok(g.run({ result: 'failure', regions: 'my-east', report: report(JSON.stringify({ failed: [{ id: 'my-east', type: 'check', message: 'lost', lists: ['OpenStreetMap cameras of my-east: 12 of 20 vanished.'] }] }), published()) }));
    assert.match(g.issues()[0].comments.at(-1), /my-east: also: OpenStreetMap cameras of my-east: 12 of 20 vanished\./);
});

test('with no label yet, gh answers nothing at all: the label is made and the issue opened (R58a)', () => {
    const g = repo();
    ok(g.run(fails(['sg'])));
    assert.equal(g.issues().length, 1);
    assert.deepEqual(g.read().labels, ['map-build']);
});

test('the same failure again adds no comment; a change does; a good later day closes (R58d)', () => {
    const g = repo();
    const chosen = (...ids) => JSON.stringify({ chosen: ids });
    const day = (lines, result = 'failure') => g.run({ result, report: report(...lines) });
    ok(day([chosen(...IDS), failed('sg'), published(...IDS.slice(1))]));
    ok(day([chosen('sg'), failed('sg'), published()]));
    assert.equal(g.issues()[0].comments.length, 0);
    ok(day([chosen('sg'), failed('sg', 'could not download x.md5', 'download'), published()]));
    assert.equal(g.issues()[0].comments.length, 1);
    ok(day([chosen('sg'), failed('sg', 'could not download x.md5', 'download'), published()]));
    assert.equal(g.issues()[0].comments.length, 1);
    ok(day([chosen('sg'), published('sg')], 'success'));
    assert.equal(g.issues()[0].open, false);
});

test('a scheduled day with nothing to build leaves the issue and its warnings as they are (R58c)', () => {
    const g = repo();
    ok(g.run({ report: report(warning('sg')) }));
    ok(g.run({ report: JSON.stringify({ chosen: [] }) }));
    assert.equal(g.issues()[0].open, true);
    assert.equal(g.issues()[0].comments.length, 0);
    // a day that builds only another region keeps sg's warning
    ok(g.run({ report: report(JSON.stringify({ chosen: ['au-wa'] }), published('au-wa')) }));
    assert.equal(g.issues()[0].title, 'Map build warning: saved border used for sg');
});

test('the last step says it once, not on each of three days (R58d)', () => {
    const g = repo();
    for (let i = 0; i < 3; i++) ok(stopped(g));
    assert.equal(g.issues().length, 1);
    assert.equal(g.issues()[0].comments.length, 0);
    ok(g.run(fails(['sg'])));
    ok(stopped(g));
    ok(stopped(g));
    assert.equal(g.issues()[0].comments.length, 2, 'the failure of sg, then once that the run stopped');
});

/** What a scheduled run with every published map fresh hands to the issue job: the real choice, against the fake release. */
function idleDay(g) {
    const file = path.join(tmp(), 'report.jsonl');
    const r = spawnSync(process.execPath, [failures, 'stale'], {
        encoding: 'utf8',
        env: { ...process.env, PATH: `${g.bin}:${process.env.PATH}`, MAPS_TODAY: '2027-01-02', MAPS_REPORT: file, GITHUB_ENV: '', GITHUB_OUTPUT: '', GITHUB_STEP_SUMMARY: '' },
    });
    ok(r);
    return { report: fs.readFileSync(file, 'utf8') };
}

test('all uploaded but the last check failed: the next day, nothing to build, closes the issue (R60)', () => {
    const g = repo();
    ok(g.run({ result: 'failure', report: JSON.stringify({ general: 'the release could not be checked against manifest.json: HTTP 500' }) }));
    assert.equal(g.issues()[0].open, true);
    ok(g.run(idleDay(g)));
    assert.equal(g.issues()[0].open, false);
});

test('day 1 good, day 2 dies before the choice: day 3 closes the issue about the run (R60)', () => {
    const g = repo();
    ok(stopped(g));
    ok(g.run(idleDay(g)));
    assert.equal(g.issues()[0].open, false);
});

test('sg failed and was published from a computer: the next scheduled day closes the issue (R60)', () => {
    const g = repo();
    ok(g.run(fails(['sg'])));
    ok(g.run(idleDay(g)));
    assert.equal(g.issues()[0].open, false);
});

test('a fresh region whose zip does not match the manifest keeps the issue open (R60)', () => {
    const g = repo();
    ok(g.run(fails(['sg', 'au-wa'])));
    g.stale('au-wa');
    ok(g.run(idleDay(g)));
    let [issue] = g.issues();
    assert.equal(issue.open, true);
    assert.equal(issue.title, 'Map build failed: au-wa');
    const said = issue.comments.length;
    ok(g.run(idleDay(g)));
    [issue] = g.issues();
    assert.equal(issue.comments.length, said, 'nothing new, nothing said');
});

test('a day with nothing to build leaves a warning that is still true (R60)', () => {
    const g = repo();
    ok(g.run({ report: warning('sg') }));
    ok(g.run(idleDay(g)));
    assert.equal(g.issues()[0].open, true);
    assert.equal(g.issues()[0].comments.length, 0);
});

test('"the run stopped" added to an sg issue is not closed by a pass of sg alone (R60)', () => {
    for (const before of [fails(['sg']), { report: warning('sg') }]) {
        const g = repo();
        ok(g.run(before));
        ok(stopped(g));
        assert.match(g.issues()[0].body, /^<!-- map-build \{"failed":\["\*"(,"sg")?\].*"full":true.*\} -->\n/);
        ok(g.run({ regions: 'sg', report: published('sg') }));
        assert.equal(g.issues()[0].open, true);
        ok(g.run(idleDay(g)));
        assert.equal(g.issues()[0].open, false);
    }
});

test('an open border opens a warning that says so; the next clean run of that region closes it (N10f)', () => {
    const g = repo();
    const open = JSON.stringify({ list: { id: 'my-peninsular', text: 'no usable outline of TH: its cameras are left out', open: true } });
    assert.equal(g.run({ report: open }).status, 0);
    const issue = g.issues()[0];
    assert.equal(issue.title, 'Map build warning: open border for my-peninsular');
    assert.match(issue.body, /no usable outline of TH/);
    assert.doesNotMatch(issue.body, /saved source list|saved Singapore border/);
    assert.equal(g.run({ regions: 'my-peninsular' }).status, 0);
    assert.equal(g.issues()[0].open, false);
});

test('N13: the issue about "the run" closes only after a run over all regions', () => {
    const g = repo();
    const s = g.read();
    s.labels.push('map-build');
    s.issues.push({ number: 1, open: true, title: 'Map build failed: the run', labels: ['map-build'], comments: [],
        body: '<!-- map-build {"failed":["*"],"warned":[],"full":true} -->\ntext' });
    fs.writeFileSync(path.join(g.bin, 'state.json'), JSON.stringify(s));
    ok(g.run({ regions: IDS.slice(0, 7).join(' ') }));
    assert.equal(g.issues()[0].open, true);
    assert.match(g.issues()[0].comments.at(-1), /the run \(it closes when a run over all regions passes\)/);
    ok(g.run());
    assert.equal(g.issues()[0].open, false);
});

test('N13: a run that died before it said why does not claim a new region has a published version', () => {
    const g = repo();
    ok(g.run({ result: 'failure', regions: 'nz' }));
    assert.match(g.issues()[0].body, /- nz: Users keep the current version, where one is published\./);
});
