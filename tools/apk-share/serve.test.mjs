// Download server tests. Temporary folders and a fake APK only. Run: node --test tools/apk-share/serve.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import crypto from 'node:crypto';
import {existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, statSync, utimesSync, writeFileSync} from 'node:fs';
import {tmpdir} from 'node:os';
import path from 'node:path';
import {spawn} from 'node:child_process';
import {createRequire} from 'node:module';
import {fileURLToPath} from 'node:url';

const require = createRequire(import.meta.url);
const here = path.dirname(fileURLToPath(import.meta.url));
const {setSitePassword} = require('./site-access.cjs');
const PASSWORD = 'quiet orange lantern seven';
const APK = Buffer.from('PK\u0003\u0004 fake apk for tests ' + 'x'.repeat(5000));
const SHA = crypto.createHash('sha256').update(APK).digest('hex');

function temporary(withPassword = true) {
  const dir = mkdtempSync(path.join(tmpdir(), 'apk-share-'));
  const auth = path.join(dir, '.auth');
  const apk = path.join(dir, 'zker-car-probe-0.1.0-7-debug.apk');
  writeFileSync(apk, APK);
  if (withPassword) setSitePassword(auth, PASSWORD);
  return {dir, auth, apk, done: () => rmSync(dir, {recursive: true, force: true})};
}

async function freePort() {
  const probe = http.createServer();
  await new Promise(resolve => probe.listen(0, '127.0.0.1', resolve));
  const {port} = probe.address();
  await new Promise(resolve => probe.close(resolve));
  return port;
}

async function start(t, env = {}) {
  const port = await freePort();
  return new Promise((resolve, reject) => {
    const child = spawn(process.execPath, [path.join(here, 'serve.cjs')], {
      env: {...process.env, PORT: String(port), APK_SHARE_AUTH_DIR: t.auth, APK_SHARE_FILE: t.apk, APK_SHARE_LABEL: '0.1.0 (build 7, abc1234)', APK_SHARE_LOG_DIR: path.join(t.dir, '.logs'), ...env},
    });
    let output = '';
    const timer = setTimeout(() => reject(new Error('server did not start: ' + output)), 10000);
    child.stdout.on('data', chunk => {
      output += chunk;
      if (/gate: ON/.test(output)) { clearTimeout(timer); resolve({child, base: `http://127.0.0.1:${port}`, output: () => output}); }
    });
    child.stderr.on('data', chunk => { output += chunk; });
    child.on('exit', code => { clearTimeout(timer); resolve({child, code, output: () => output}); });
  });
}

const html = {accept: 'text/html'};
const tunnel = {'x-forwarded-proto': 'https', 'cf-connecting-ip': '203.0.113.7'};
async function signIn(base, headers = {}) {
  const response = await fetch(base + '/__site/login', {method: 'POST', redirect: 'manual',
    headers: {'content-type': 'application/x-www-form-urlencoded', ...headers}, body: new URLSearchParams({password: PASSWORD, next: '/'}).toString()});
  assert.equal(response.status, 303);
  return (response.headers.get('set-cookie') || '').split(';')[0];
}
async function downloadLink(base, cookie) {
  const page = await fetch(base + '/', {headers: {cookie, ...html}});
  assert.equal(page.status, 200);
  const body = await page.text();
  const match = /action="(\/d\/[A-Za-z0-9_-]{43}\/zker-car-probe-0\.1\.0-7-debug\.apk)"/.exec(body);
  assert.ok(match, 'landing page has a one-time download link');
  return {link: match[1], body, page};
}

test('refuses to start without a password', async () => {
  const t = temporary(false);
  try {
    const server = await start(t);
    assert.equal(server.code, 1);
    assert.match(server.output(), /needs a site password/);
  } finally { t.done(); }
});

test('refuses to start when the APK is missing', async () => {
  const t = temporary();
  try {
    const server = await start(t, {APK_SHARE_FILE: path.join(t.dir, 'missing.apk')});
    assert.equal(server.code, 1);
    assert.match(server.output(), /APK not found/);
  } finally { t.done(); }
});

test('before sign-in nothing is served: page redirects, APK and guessed links get 401', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const root = await fetch(s.base + '/', {headers: html, redirect: 'manual'});
    assert.equal(root.status, 303);
    assert.equal(root.headers.get('location'), '/__site/login');
    for (const target of ['/zker-car-probe-0.1.0-7-debug.apk', '/probe.apk', '/.auth/site-password.json', '/serve.cjs']) {
      const response = await fetch(s.base + target, {redirect: 'manual'});
      assert.equal(response.status, 401, target);
      assert.doesNotMatch(await response.text(), /PK|fake apk|app/i, target);
    }
    const guessed = await fetch(s.base + '/d/' + 'A'.repeat(43) + '/zker-car-probe-0.1.0-7-debug.apk');
    assert.equal(guessed.status, 401);
    const login = await fetch(s.base + '/__site/login');
    const body = await login.text();
    assert.doesNotMatch(body, /probe|zeekr|zker|apk/i, 'sign-in page is neutral');
    assert.match(login.headers.get('x-robots-tag'), /noindex/);
  } finally { s.child.kill(); t.done(); }
});

test('signed in: landing page shows the hash; cookie download and one-time link return the exact file', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const cookie = await signIn(s.base);
    const {link, body, page} = await downloadLink(s.base, cookie);
    assert.match(body, new RegExp(SHA.match(/.{8}/g).join(" ")));
    assert.ok(body.includes('Version 0.1.0 (build 7, abc1234)'), 'landing page shows the version');
    assert.match(page.headers.get('cache-control'), /no-store/);
    assert.match(page.headers.get('x-robots-tag'), /noindex/);
    const direct = await fetch(s.base + '/zker-car-probe-0.1.0-7-debug.apk', {headers: {cookie}});
    assert.equal(direct.status, 200);
    assert.deepEqual(Buffer.from(await direct.arrayBuffer()), APK);
    // The one-time link works with no cookie at all (download managers)
    const viaLink = await fetch(s.base + link);
    assert.equal(viaLink.status, 200);
    assert.equal(viaLink.headers.get('content-type'), 'application/vnd.android.package-archive');
    assert.match(viaLink.headers.get('content-disposition'), /attachment; filename="zker-car-probe-0.1.0-7-debug.apk"/);
    assert.equal(Number(viaLink.headers.get('content-length')), APK.length);
    assert.equal(crypto.createHash('sha256').update(Buffer.from(await viaLink.arrayBuffer())).digest('hex'), SHA);
    assert.equal((await fetch(s.base + '/nothing-here', {headers: {cookie}})).status, 404);
    assert.equal((await fetch(s.base + '/', {method: 'POST', headers: {cookie}})).status, 405);
  } finally { s.child.kill(); t.done(); }
});

test('one-time links run out after 5 uses and do not work for another file name', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const cookie = await signIn(s.base);
    const {link} = await downloadLink(s.base, cookie);
    const renamed = link.replace('zker-car-probe-0.1.0-7-debug.apk', 'other.apk');
    assert.equal((await fetch(s.base + renamed)).status, 404, 'a valid link for an unlisted name is 404 and not used up');
    for (let i = 0; i < 5; i++) assert.equal((await fetch(s.base + link)).status, 200, 'use ' + (i + 1));
    const spent = await fetch(s.base + link);
    assert.equal(spent.status, 401);
    const message = await spent.text();
    assert.match(message, /Reload the download page/);
    assert.doesNotMatch(message, /Sign in/);
  } finally { s.child.kill(); t.done(); }
});

test('behind the tunnel: Secure cookie, and wrong passwords lock out per visitor', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const response = await fetch(s.base + '/__site/login', {method: 'POST', redirect: 'manual',
      headers: {'content-type': 'application/x-www-form-urlencoded', ...tunnel}, body: new URLSearchParams({password: PASSWORD}).toString()});
    assert.match(response.headers.get('set-cookie'), /^__Host-site_session=.*; Secure$/);
    const attacker = {'x-forwarded-proto': 'https', 'cf-connecting-ip': '198.51.100.9'};
    for (let i = 0; i < 10; i++) {
      await fetch(s.base + '/__site/login', {method: 'POST', redirect: 'manual',
        headers: {'content-type': 'application/x-www-form-urlencoded', ...attacker}, body: new URLSearchParams({password: 'wrong ' + i}).toString()});
    }
    const locked = await fetch(s.base + '/__site/login', {method: 'POST', redirect: 'manual',
      headers: {'content-type': 'application/x-www-form-urlencoded', ...attacker}, body: new URLSearchParams({password: PASSWORD}).toString()});
    assert.equal(locked.status, 429);
    await signIn(s.base, tunnel);
  } finally { s.child.kill(); t.done(); }
});

test('stops by itself after the time limit', async () => {
  const t = temporary();
  try {
    const port = await freePort();
    const child = spawn(process.execPath, [path.join(here, 'serve.cjs')], {
      env: {...process.env, PORT: String(port), APK_SHARE_AUTH_DIR: t.auth, APK_SHARE_FILE: t.apk, APK_SHARE_MINUTES: '0.02'},
    });
    let output = '';
    child.stdout.on('data', chunk => { output += chunk; });
    const code = await new Promise(resolve => child.on('exit', resolve));
    assert.equal(code, 0);
    assert.match(output, /Time limit reached/);
  } finally { t.done(); }
});

// ---- Older builds list (APK_SHARE_BUILD_DIR points the server at a temporary folder, never at app/build) ----
const REAL_BUILD = path.join(here, '..', '..', 'app', 'build');
const snapshot = dir => existsSync(dir) ? readdirSync(dir).sort().map(name => { const s = statSync(path.join(dir, name)); return `${name}|${s.size}|${s.mtimeMs}`; }).join('\n') : '';
const REAL_BEFORE = snapshot(REAL_BUILD);
const cleanName = (version, build) => `zker-car-probe-${version}-${build}-debug.apk`;
const contentOf = name => Buffer.from('PK\u0003\u0004 fake build ' + name + ' ' + 'y'.repeat(2000 + name.length));
const shaOf = name => crypto.createHash('sha256').update(contentOf(name)).digest('hex');

// files: names to create (content derived from the name); newest: the name build-info.json points at
function builds(files, newest, {info = true} = {}) {
  const dir = mkdtempSync(path.join(tmpdir(), 'apk-share-builds-'));
  const auth = path.join(dir, '.auth');
  const buildDir = path.join(dir, 'build');
  mkdirSync(buildDir);
  setSitePassword(auth, PASSWORD);
  for (const name of files) writeFileSync(path.join(buildDir, name), contentOf(name));
  if (info) writeFileSync(path.join(buildDir, 'build-info.json'), JSON.stringify({apk: newest, versionName: '9.9.9', label: '9.9.9 (build test)'}));
  return {dir, auth, buildDir, apk: null, done: () => rmSync(dir, {recursive: true, force: true})};
}
const startBuilds = (t, env = {}) => start(t, {APK_SHARE_BUILD_DIR: t.buildDir, APK_SHARE_FILE: '', ...env});
async function page(s, cookie) {
  const response = await fetch(s.base + '/', {headers: {cookie, ...html}});
  assert.equal(response.status, 200);
  return {response, body: await response.text()};
}
const olderRows = body => [...body.matchAll(/href="\/d\/[A-Za-z0-9_-]{43}\/(zker-(?:car-probe|hub-link)-[^"]+)"/g)].map(m => m[1]);
const escRe = s => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
async function linkFor(s, cookie, name) {
  const {body} = await page(s, cookie);
  const escaped = escRe(name);
  const match = new RegExp(`(?:action|href)="(/d/[A-Za-z0-9_-]{43}/${escaped})"`).exec(body);
  assert.ok(match, 'link for ' + name);
  return match[1];
}
const NEWEST = cleanName('0.5.0', 36);
function rawGet(base, target, cookie) {
  return new Promise((resolve, reject) => {
    const {port} = new URL(base);
    http.get({host: '127.0.0.1', port, path: target, headers: {cookie}}, res => {
      let body = ''; res.on('data', chunk => { body += chunk; }); res.on('end', () => resolve({status: res.statusCode, body}));
    }).on('error', reject);
  });
}

test('L-1: no older builds -> no details element, page identical to the pre-change page (token masked)', async () => {
  const t = builds([NEWEST], NEWEST); const s = await startBuilds(t);
  try {
    const cookie = await signIn(s.base);
    const {body} = await page(s, cookie);
    assert.ok(!/<details/.test(body));
    const built = statSync(path.join(t.buildDir, NEWEST)).mtime.toISOString().slice(0, 16).replace('T', ' ');
    const size = (contentOf(NEWEST).length / 1024).toFixed(0);
    const sha = shaOf(NEWEST).match(/.{8}/g).join(' ');
    const expected = `<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="robots" content="noindex, nofollow"><title>Download</title><link rel="stylesheet" href="/__site/login.css"></head>
<body><main class="gate"><h1>Zker Hub Link</h1><p class="lead">Read-only app for the car screen. Version 9.9.9 (build test), ${size} KB, built ${built} UTC.</p>
<form method="get" action="/d/TOKEN/${NEWEST}"><button type="submit">Download ${NEWEST}</button></form>
<p class="lead">The button works for 30 minutes. If it stops working, reload this page.</p>
<p class="lead">SHA-256: <code>${sha}</code></p>
<form method="get" action="/__site/logout"><button type="submit">Sign out</button></form></main></body></html>`;
    assert.equal(body.replace(/\/d\/[A-Za-z0-9_-]{43}\//, '/d/TOKEN/'), expected);
  } finally { s.child.kill(); t.done(); }
});

test('L-2, L-4, items 6, 7: only clean builds are counted; junk, idsig, .APK and folders are left out and the server starts', async () => {
  const older = [cleanName('0.4.0', 31), cleanName('0.3.0', 27), cleanName('0.2.1', 23)];
  const junk = ['zker-car-probe-0.5.0-33-dirty-debug.apk', 'aligned.apk', 'unsigned.apk', 'notes.txt', cleanName('0.4.0', 31) + '.idsig',
    'zker-car-probe-0.4.0-30-debug.APK', 'zker-car-probe-0.4.0-29-Debug.apk', 'x-' + cleanName('0.4.0', 28)];
  const t = builds([NEWEST, ...older, ...junk], NEWEST);
  mkdirSync(path.join(t.buildDir, cleanName('0.1.0', 5)));
  const s = await startBuilds(t);
  try {
    const {body} = await page(s, await signIn(s.base));
    assert.ok(body.includes('<summary>Older builds (3)</summary>'));
    assert.match(body, /<details class="older">/);
    assert.ok(!/<details[^>]* open/.test(body), 'collapsed by default');
    assert.deepEqual(olderRows(body), older);
  } finally { s.child.kill(); t.done(); }
});

test('L-2: exactly one older build says (1)', async () => {
  const t = builds([NEWEST, cleanName('0.4.0', 31)], NEWEST); const s = await startBuilds(t);
  try {
    const {body} = await page(s, await signIn(s.base));
    assert.ok(body.includes('<summary>Older builds (1)</summary>'));
    assert.equal(olderRows(body).length, 1);
  } finally { s.child.kill(); t.done(); }
});

test('L-3: 25 older builds -> 20 rows, newest first, summary says 20 of 25', async () => {
  const names = []; for (let b = 1; b <= 25; b++) names.push(cleanName('0.1.0', b));
  const t = builds([NEWEST, ...names], NEWEST); const s = await startBuilds(t);
  try {
    const {body} = await page(s, await signIn(s.base));
    assert.ok(body.includes('<summary>Older builds (20 of 25)</summary>'));
    assert.deepEqual(olderRows(body), names.slice(5).reverse());
  } finally { s.child.kill(); t.done(); }
});

test('items 4, 5, M6: newest is the name in build-info, not the highest number; numeric sort; ties by version then name', async () => {
  const newestName = cleanName('0.4.0', 31);
  const names = [cleanName('0.4.0', 36), cleanName('0.1.0', 9), cleanName('0.1.0', 12), cleanName('0.10.0', 20), cleanName('0.9.0', 20), cleanName('0.9.0', 100)];
  const t = builds([newestName, ...names], newestName); const s = await startBuilds(t);
  try {
    const {body} = await page(s, await signIn(s.base));
    assert.ok(body.includes(`/${newestName}"><button`), 'newest section is the one build-info names');
    assert.deepEqual(olderRows(body), [cleanName('0.9.0', 100), cleanName('0.4.0', 36), cleanName('0.10.0', 20), cleanName('0.9.0', 20), cleanName('0.1.0', 12), cleanName('0.1.0', 9)]);
    assert.ok(body.includes('Older builds (6)'));
  } finally { s.child.kill(); t.done(); }
});

test('mixed old commit-count numbers and new version-derived numbers sort newest first', async () => {
  const hub = (version, build) => `zker-hub-link-${version}-${build}-debug.apk`;
  const newestName = hub('0.20.78', 207800);
  const older = [hub('0.20.77', 207700), hub('0.20.0', 200000), hub('0.19.5', 1100), hub('0.5.0', 999), hub('0.4.0', 31)];
  const t = builds([hub('0.4.0', 31), newestName, hub('0.19.5', 1100), hub('0.20.0', 200000), hub('0.20.77', 207700), hub('0.5.0', 999)], newestName); const s = await startBuilds(t);
  try {
    const {body} = await page(s, await signIn(s.base));
    assert.deepEqual(olderRows(body), older);
  } finally { s.child.kill(); t.done(); }
});

test('rename: newest zker-hub-link build is served; older list mixes both prefixes by build number; junk still refused', async () => {
  const hub = (version, build) => `zker-hub-link-${version}-${build}-debug.apk`;
  const rel = (version, build) => `zker-hub-link-${version}-${build}.apk`;
  const newestName = rel('0.21.9', 210900);
  const older = [rel('0.21.8', 210800), hub('0.7.0', 39), cleanName('0.6.0', 38), hub('0.5.0', 37), cleanName('0.4.0', 31)];
  const junk = ['zker-hub-link-0.21.9-210900-dirty.apk', 'zker-hub-link-0.7.1-41-dirty-debug.apk', 'x-' + hub('0.4.0', 28), hub('0.4.0', 30) + '.idsig', 'zker-hub-link-0.4.0-29-debug.APK'];
  const t = builds([newestName, ...older, ...junk], newestName); const s = await startBuilds(t);
  try {
    const {body} = await page(s, await signIn(s.base));
    assert.ok(body.includes(`/${newestName}"><button`), 'newest hub-link build is the top section');
    assert.deepEqual(olderRows(body), older);
    assert.ok(body.includes('Older builds (5)'));
  } finally { s.child.kill(); t.done(); }
});

test('R63: of two builds of one version the one build-info.json names (build 1) is served, build 0 listed as older', async () => {
  const rel = build => `zker-hub-link-1.1.1-${build}.apk`;
  const t = builds([rel(1010100), rel(1010101)], rel(1010101)); const s = await startBuilds(t);
  try {
    const {body} = await page(s, await signIn(s.base));
    assert.ok(body.includes(`/${rel(1010101)}"><button`), 'build 1 is the top section');
    assert.deepEqual(olderRows(body), [rel(1010100)]);
  } finally { s.child.kill(); t.done(); }
});

test('L-5: newest is a dirty build -> top section unchanged, list is clean builds only', async () => {
  const dirty = 'zker-car-probe-0.5.0-37-dirty-debug.apk';
  const t = builds([dirty, NEWEST, cleanName('0.4.0', 31)], dirty); const s = await startBuilds(t);
  try {
    const {body} = await page(s, await signIn(s.base));
    assert.ok(body.includes('/' + dirty + '"'), 'top section is the dirty build');
    assert.deepEqual(olderRows(body), [NEWEST, cleanName('0.4.0', 31)]);
    assert.ok(body.includes('Older builds (2)'));
  } finally { s.child.kill(); t.done(); }
});

test('L-6, items 10, 14: a listed build downloads with the cookie: exact bytes, newest-build headers, KB and UTC date in the row', async () => {
  const older = cleanName('0.4.0', 31);
  const t = builds([NEWEST, older], NEWEST);
  const when = new Date('2026-03-04T05:06:59Z'); utimesSync(path.join(t.buildDir, older), when, when);
  const s = await startBuilds(t);
  try {
    const cookie = await signIn(s.base);
    const {body} = await page(s, cookie);
    assert.ok(body.includes('2026-03-04 05:06 UTC'));
    assert.ok(body.includes(`${(contentOf(older).length / 1024).toFixed(0)} KB`));
    assert.ok(body.includes(shaOf(older).match(/.{8}/g).join(' ')));
    assert.ok(body.includes('0.4.0') && body.includes('build 31'));
    const get = await fetch(s.base + '/' + older, {headers: {cookie}});
    assert.equal(get.status, 200);
    assert.equal(get.headers.get('content-type'), 'application/vnd.android.package-archive');
    assert.equal(get.headers.get('content-disposition'), `attachment; filename="${older}"`);
    assert.equal(Number(get.headers.get('content-length')), contentOf(older).length);
    assert.match(get.headers.get('cache-control'), /no-store/);
    assert.equal(get.headers.get('x-content-type-options'), 'nosniff');
    assert.deepEqual(Buffer.from(await get.arrayBuffer()), contentOf(older));
    const head = await fetch(s.base + '/' + older, {method: 'HEAD', headers: {cookie}});
    assert.equal(head.status, 200);
    assert.equal(Number(head.headers.get('content-length')), contentOf(older).length);
    assert.equal((await head.arrayBuffer()).byteLength, 0);
    for (const method of ['POST', 'PUT']) assert.equal((await fetch(s.base + '/' + older, {method, headers: {cookie}})).status, 405, method);
  } finally { s.child.kill(); t.done(); }
});

test('L-7, item 9: a listed build without the password gets the gate, no file bytes', async () => {
  const older = cleanName('0.4.0', 31);
  const t = builds([NEWEST, older], NEWEST); const s = await startBuilds(t);
  try {
    const asPage = await fetch(s.base + '/' + older, {headers: html, redirect: 'manual'});
    assert.equal(asPage.status, 303);
    assert.match(asPage.headers.get('location'), /^\/__site\/login/);
    const plain = await fetch(s.base + '/' + older, {redirect: 'manual'});
    assert.equal(plain.status, 401);
    assert.doesNotMatch(await plain.text(), /PK|fake build|app/i);
    assert.equal((await fetch(s.base + '/d/' + 'A'.repeat(43) + '/' + older)).status, 401);
  } finally { s.child.kill(); t.done(); }
});

test('L-8, items 3, 11: unlisted, traversal, encoded, odd and prototype names are all 404 (and ?x=1 still matches)', async () => {
  const older = cleanName('0.4.0', 31);
  const dirty = 'zker-car-probe-0.5.0-33-dirty-debug.apk';
  const t = builds([NEWEST, older, dirty, 'unsigned.apk'], NEWEST); const s = await startBuilds(t);
  try {
    const cookie = await signIn(s.base);
    const targets = ['/' + dirty, '/unsigned.apk', '/build-info.json', '/' + older.toUpperCase(), '/' + older.replace('.apk', '.APK'),
      '/..%2Fbuild-info.json', '/%2E%2E/build-info.json', '/..%2F..%2Fbuild-info.json', '/' + older + '%00', '/' + older.replace('zker', 'z%65ker'),
      '/' + older + '/', '/constructor', '/__proto__', '/toString', '/hasOwnProperty', '/valueOf'];
    for (const target of targets) {
      const response = await rawGet(s.base, target, cookie); // raw, because fetch would tidy up /%2E and //
      assert.equal(response.status, 404, target);
      assert.doesNotMatch(response.body, /PK|fake build/);
    }
    // The URL parser turns these into '/', so they get the landing page and never a file
    for (const target of ['/%2E', '//' + older]) {
      const response = await rawGet(s.base, target, cookie);
      assert.doesNotMatch(response.body, /PK|fake build/, target);
      assert.ok(!response.body.includes('filename='), target);
    }
    const token = (await linkFor(s, cookie, NEWEST)).split('/')[2];
    for (const name of ['constructor', '__proto__', dirty, 'build-info.json', older.toUpperCase(), '..%2Fbuild-info.json']) {
      const response = await fetch(`${s.base}/d/${token}/${name}`);
      assert.equal(response.status, 404, name);
      assert.doesNotMatch(await response.text(), /PK|fake build/);
    }
    const query = await fetch(s.base + '/' + older + '?x=1', {headers: {cookie}});
    assert.equal(query.status, 200);
    assert.deepEqual(Buffer.from(await query.arrayBuffer()), contentOf(older));
  } finally { s.child.kill(); t.done(); }
});

test('L-9, item 2: a listed file deleted after startup -> 404 (cookie and token routes), server keeps running', async () => {
  const older = cleanName('0.4.0', 31);
  const t = builds([NEWEST, older], NEWEST); const s = await startBuilds(t);
  try {
    const cookie = await signIn(s.base);
    const link = await linkFor(s, cookie, older);
    rmSync(path.join(t.buildDir, older));
    assert.equal((await fetch(s.base + '/' + older, {headers: {cookie}})).status, 404);
    assert.equal((await fetch(s.base + link)).status, 404);
    assert.equal((await fetch(s.base + link, {method: 'HEAD'})).status, 404);
    assert.equal(s.child.exitCode, null, 'server still running');
    const {body} = await page(s, cookie);
    assert.ok(body.includes(NEWEST));
    rmSync(path.join(t.buildDir, NEWEST));
    assert.equal((await fetch(s.base + '/' + NEWEST, {headers: {cookie}})).status, 404);
    assert.equal(s.child.exitCode, null);
    assert.equal((await fetch(s.base + '/', {headers: {cookie, ...html}})).status, 200);
  } finally { s.child.kill(); t.done(); }
});

test('M1: older builds download through the same one-time link with no cookie; uses are shared and run out after 5', async () => {
  const older = cleanName('0.4.0', 31);
  const t = builds([NEWEST, older], NEWEST); const s = await startBuilds(t);
  try {
    const cookie = await signIn(s.base);
    const {body} = await page(s, cookie);
    const tokens = new Set([...body.matchAll(/\/d\/([A-Za-z0-9_-]{43})\//g)].map(m => m[1]));
    assert.equal(tokens.size, 1, 'one token per page load');
    const token = [...tokens][0];
    const first = await fetch(`${s.base}/d/${token}/${older}`);
    assert.equal(first.status, 200);
    assert.equal(first.headers.get('content-disposition'), `attachment; filename="${older}"`);
    assert.deepEqual(Buffer.from(await first.arrayBuffer()), contentOf(older));
    for (const [i, name] of [NEWEST, older, NEWEST, older].entries()) assert.equal((await fetch(`${s.base}/d/${token}/${name}`)).status, 200, 'use ' + (i + 2));
    assert.equal((await fetch(`${s.base}/d/${token}/${older}`)).status, 401);
    assert.equal((await fetch(`${s.base}/d/${token}/${NEWEST}`)).status, 401);
    const other = await page(s, cookie);
    assert.ok(!other.body.includes(token), 'the next page load has a new token');
  } finally { s.child.kill(); t.done(); }
});

test('M4: unreadable entries are skipped and the server starts', async () => {
  const t = builds([NEWEST, cleanName('0.4.0', 31)], NEWEST);
  mkdirSync(path.join(t.buildDir, cleanName('0.3.0', 27)));
  const s = await startBuilds(t);
  try {
    assert.equal(s.code, undefined, 'server started');
    const {body} = await page(s, await signIn(s.base));
    assert.deepEqual(olderRows(body), [cleanName('0.4.0', 31)]);
  } finally { s.child.kill(); t.done(); }
});

test('M7: build-info.json missing -> startup fails as before', async () => {
  const t = builds([NEWEST, cleanName('0.4.0', 31)], NEWEST, {info: false});
  try {
    const s = await startBuilds(t);
    assert.equal(s.code, 1);
    assert.match(s.output(), /No build found/);
  } finally { t.done(); }
});

test('L-11: APK_SHARE_FILE (test mode) has no list, even with other APKs beside it', async () => {
  const t = builds([NEWEST, cleanName('0.4.0', 31)], NEWEST);
  const s = await start(t, {APK_SHARE_BUILD_DIR: t.buildDir, APK_SHARE_FILE: path.join(t.buildDir, NEWEST)});
  try {
    const cookie = await signIn(s.base);
    const {body} = await page(s, cookie);
    assert.ok(!/<details/.test(body));
    assert.equal((await fetch(s.base + '/' + cleanName('0.4.0', 31), {headers: {cookie}})).status, 404);
  } finally { s.child.kill(); t.done(); }
});

test('item 12: CSP blocks inline styles, so the page has no style attribute or block; styles are in site-login.css', async () => {
  const t = builds([NEWEST, cleanName('0.4.0', 31)], NEWEST); const s = await startBuilds(t);
  try {
    const {body, response} = await page(s, await signIn(s.base));
    assert.ok(!/\sstyle=/i.test(body) && !/<style/i.test(body));
    assert.ok(!/<script/i.test(body) && !/\son\w+=/i.test(body));
    assert.match(response.headers.get('content-security-policy'), /style-src 'self'/);
    const css = await (await fetch(s.base + '/__site/login.css')).text();
    assert.match(css, /details\.older/);
  } finally { s.child.kill(); t.done(); }
});

test('L-12, item 15: build.sh keeps 10 APKs by default; range and prune lines unchanged', () => {
  const script = readFileSync(path.join(here, '..', '..', 'app', 'build.sh'), 'utf8');
  assert.match(script, /^KEEP_APKS=10$/m);
  assert.match(script, /"\$KEEP_APKS" -lt 1 \] \|\| \[ "\$KEEP_APKS" -gt 50 \]/);
  assert.match(script, /ls -t -- zker-\*\.apk .*tail -n \+\"\$KEEP_APKS\"/);
});

// ---- N1: live refresh (the server re-reads build-info.json and the folder on every page load and download) ----
const writeInfo = (t, apk) => writeFileSync(path.join(t.buildDir, 'build-info.json'), JSON.stringify({apk, versionName: '9.9.9', label: '9.9.9 (build test)'}));
const addBuild = (t, name, bytes = contentOf(name)) => writeFileSync(path.join(t.buildDir, name), bytes);
const hashCount = (s, name) => (s.output().match(new RegExp('^hashed ' + escRe(name) + '$', 'gm')) || []).length;
const startLive = (t, env = {}) => startBuilds(t, {APK_SHARE_LOG_HASH: '1', ...env});
const shaText = bytes => crypto.createHash('sha256').update(bytes).digest('hex').match(/.{8}/g).join(' ');

test('R1: a new build and build-info.json appear without a restart: new top section, old one listed, downloads give the new bytes and SHA', async () => {
  const A = cleanName('0.5.0', 36), B = cleanName('0.5.1', 37);
  const t = builds([A], A); const s = await startLive(t);
  try {
    const cookie = await signIn(s.base);
    const before = await page(s, cookie);
    assert.ok(before.body.includes('/' + A + '"><button') && !/<details/.test(before.body));
    addBuild(t, B); writeInfo(t, B);
    const after = await page(s, cookie);
    assert.ok(after.body.includes('/' + B + '"><button'), 'top section is B');
    assert.ok(after.body.includes(shaText(contentOf(B))), 'B SHA on the page');
    assert.ok(after.body.includes('Older builds (1)'));
    assert.deepEqual(olderRows(after.body), [A]);
    const link = await linkFor(s, cookie, B);
    const viaLink = await fetch(s.base + link);
    assert.equal(viaLink.status, 200);
    assert.deepEqual(Buffer.from(await viaLink.arrayBuffer()), contentOf(B));
    const viaCookie = await fetch(s.base + '/' + B, {headers: {cookie}});
    assert.deepEqual(Buffer.from(await viaCookie.arrayBuffer()), contentOf(B));
  } finally { s.child.kill(); t.done(); }
});

test('R2: a file whose size and mtime did not change is not hashed again', async () => {
  const A = cleanName('0.5.0', 36), O = cleanName('0.4.0', 31);
  const t = builds([A, O], A); const s = await startLive(t);
  try {
    const cookie = await signIn(s.base);
    for (let i = 0; i < 4; i++) { const {body} = await page(s, cookie); assert.deepEqual(olderRows(body), [O]); }
    await fetch(s.base + '/' + O, {headers: {cookie}});
    assert.equal(hashCount(s, A), 1, 'newest hashed once');
    assert.equal(hashCount(s, O), 1, 'older hashed once');
  } finally { s.child.kill(); t.done(); }
});

test('R3: same name, different bytes: new size or new mtime gives a new SHA and the download serves the new bytes', async () => {
  const A = cleanName('0.5.0', 36), O = cleanName('0.4.0', 31);
  const t = builds([A, O], A); const s = await startLive(t);
  try {
    const cookie = await signIn(s.base);
    await page(s, cookie);
    const bigger = Buffer.concat([contentOf(O), Buffer.from('more')]);
    addBuild(t, O, bigger);
    let {body} = await page(s, cookie);
    assert.ok(body.includes(shaText(bigger)));
    let get = await fetch(s.base + '/' + O, {headers: {cookie}});
    assert.equal(Number(get.headers.get('content-length')), bigger.length);
    assert.deepEqual(Buffer.from(await get.arrayBuffer()), bigger);
    // same size, only the mtime moves
    const same = Buffer.from(bigger); same[10] ^= 1;
    addBuild(t, O, same);
    const later = new Date(Date.now() + 60000); utimesSync(path.join(t.buildDir, O), later, later);
    ({body} = await page(s, cookie));
    assert.ok(body.includes(shaText(same)) && !body.includes(shaText(bigger)));
    get = await fetch(s.base + '/' + O, {headers: {cookie}});
    assert.deepEqual(Buffer.from(await get.arrayBuffer()), same);
    assert.equal(hashCount(s, O), 3);
  } finally { s.child.kill(); t.done(); }
});

for (const [label, damage] of [
  ['R4: build-info.json deleted', t => rmSync(path.join(t.buildDir, 'build-info.json'))],
  ['R5: build-info.json truncated', t => writeFileSync(path.join(t.buildDir, 'build-info.json'), '')],
  ['R5: build-info.json malformed', t => writeFileSync(path.join(t.buildDir, 'build-info.json'), '{"apk": "zker-car')],
  ['R5: build-info.json names a bad file name', t => writeFileSync(path.join(t.buildDir, 'build-info.json'), JSON.stringify({apk: '../x.apk'}))],
]) {
  test(label + ' while running: "No build available", downloads 404, server stays up, restoring it recovers', async () => {
    const A = cleanName('0.5.0', 36), O = cleanName('0.4.0', 31);
    const t = builds([A, O], A); const s = await startLive(t);
    try {
      const cookie = await signIn(s.base);
      const link = await linkFor(s, cookie, A);
      damage(t);
      const down = await page(s, cookie);
      assert.ok(down.body.includes('No build available'));
      assert.ok(!down.body.includes(A) && !down.body.includes(O) && !/<details/.test(down.body));
      for (const target of ['/' + A, '/' + O]) assert.equal((await fetch(s.base + target, {headers: {cookie}})).status, 404, target);
      assert.equal((await fetch(s.base + link)).status, 404);
      assert.equal((await fetch(s.base + link, {method: 'HEAD'})).status, 404);
      assert.equal(s.child.exitCode, null, 'server still running');
      writeInfo(t, A);
      const back = await page(s, cookie);
      assert.ok(back.body.includes('/' + A + '"><button') && back.body.includes('Older builds (1)'));
      assert.equal((await fetch(s.base + '/' + A, {headers: {cookie}})).status, 200);
    } finally { s.child.kill(); t.done(); }
  });
}

test('R6: a token issued while A was newest still downloads A once B is newest (A is listed); a name that disappeared is 404', async () => {
  const A = cleanName('0.5.0', 36), B = cleanName('0.5.1', 37);
  const t = builds([A], A); const s = await startLive(t);
  try {
    const cookie = await signIn(s.base);
    const link = await linkFor(s, cookie, A);
    addBuild(t, B); writeInfo(t, B);
    const ok = await fetch(s.base + link);
    assert.equal(ok.status, 200);
    assert.deepEqual(Buffer.from(await ok.arrayBuffer()), contentOf(A));
    assert.ok((await page(s, cookie)).body.includes('Older builds (1)'));
    rmSync(path.join(t.buildDir, A));
    assert.equal((await fetch(s.base + link)).status, 404);
    assert.equal((await fetch(s.base + '/' + A, {headers: {cookie}})).status, 404);
    assert.equal((await fetch(s.base + link.replace(A, 'constructor'))).status, 404);
    assert.equal((await fetch(s.base + '/d/' + 'A'.repeat(43) + '/' + A)).status, 401, 'a bad token is still 401');
    assert.equal(s.child.exitCode, null);
  } finally { s.child.kill(); t.done(); }
});

test('R7: build-info.json missing at startup still fails', async () => {
  const t = builds([NEWEST], NEWEST, {info: false});
  try {
    const s = await startLive(t);
    assert.equal(s.code, 1);
    assert.match(s.output(), /No build found/);
  } finally { t.done(); }
});

// ---- Visit log (V-1 to V-11)
const DAY = 24 * 60 * 60 * 1000;
const logPath = t => path.join(t.dir, '.logs', 'visits.jsonl');
const readVisits = t => existsSync(logPath(t)) ? readFileSync(logPath(t), 'utf8').split('\n').filter(Boolean).map(line => JSON.parse(line)) : [];
async function visitsWhere(t, predicate, min = 1) {
  for (let i = 0; i < 100; i++) {
    const found = readVisits(t).filter(predicate);
    if (found.length >= min) return found;
    await new Promise(resolve => setTimeout(resolve, 50));
  }
  assert.fail('no matching visit line: ' + JSON.stringify(readVisits(t)).slice(0, 500));
}
const visitLine = (age, extra = {}) => JSON.stringify({at: new Date(Date.now() - age * DAY).toISOString(), ip: '198.51.100.1', country: null, ua: null, method: 'GET', status: 200, event: 'page', ...extra}) + '\n';

test('V-1: signed-in page load through the tunnel logs event page with the CF ip and country', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const headers = {...tunnel, 'cf-ipcountry': 'DE', 'user-agent': 'TestAgent/1'};
    const cookie = await signIn(s.base, headers);
    assert.equal((await fetch(s.base + '/', {headers: {cookie, ...html, ...headers}})).status, 200);
    const [line] = await visitsWhere(t, v => v.event === 'page');
    assert.equal(line.ip, '203.0.113.7'); assert.equal(line.country, 'DE'); assert.equal(line.ua, 'TestAgent/1');
    assert.equal(line.method, 'GET'); assert.equal('path' in line, false); assert.equal(line.status, 200);
    assert.ok(Math.abs(Date.parse(line.at) - Date.now()) < 60000);
    assert.equal('file' in line, false);
  } finally { s.child.kill(); t.done(); }
});

test('V-2, V-3, V-11: wrong password logs signin-fail without the password; right one signin-ok; cookie and Authorization never logged', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const wrong = 'hunter2-SECRET-wrong-pass';
    const bad = await fetch(s.base + '/__site/login', {method: 'POST', redirect: 'manual', headers: {'content-type': 'application/x-www-form-urlencoded', authorization: 'Bearer AUTHSECRET123', cookie: 'tracker=COOKIESECRET456'},
      body: new URLSearchParams({password: wrong, next: '/'}).toString()});
    assert.equal(bad.status, 401);
    const cookie = await signIn(s.base, {authorization: 'Bearer AUTHSECRET123'});
    await fetch(s.base + '/?secret=QUERYSECRET789', {headers: {cookie, ...html, authorization: 'Bearer AUTHSECRET123'}});
    await visitsWhere(t, v => v.event === 'signin-fail');
    await visitsWhere(t, v => v.event === 'signin-ok');
    await visitsWhere(t, v => v.event === 'page');
    const lines = readVisits(t);
    assert.equal(lines.filter(v => v.event === 'signin-fail').length, 1, 'V-2');
    assert.equal(lines.filter(v => v.event === 'signin-ok').length, 1, 'V-3');
    assert.equal(lines.find(v => v.event === 'signin-ok').status, 303);
    const raw = readFileSync(logPath(t), 'utf8').toLowerCase();
    for (const secret of [wrong, PASSWORD, 'AUTHSECRET123', 'COOKIESECRET456', 'QUERYSECRET789', cookie.split('=')[1], 'site_session', 'authorization', 'cookie']) assert.ok(!raw.includes(secret.toLowerCase()), 'log leaks ' + secret);
  } finally { s.child.kill(); t.done(); }
});

test('V-4, V-5: token download logs download with file and <token> (real token absent); spent or bad token logs link-expired', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const cookie = await signIn(s.base);
    const {link} = await downloadLink(s.base, cookie);
    const realToken = link.split('/')[2];
    for (let i = 0; i < 5; i++) assert.equal((await fetch(s.base + link)).status, 200);
    assert.equal((await fetch(s.base + link)).status, 401, 'sixth use is refused');
    assert.equal((await fetch(s.base + '/d/' + 'B'.repeat(43) + '/zker-car-probe-0.1.0-7-debug.apk')).status, 401);
    assert.equal((await fetch(s.base + '/d/plainsecret/x.apk')).status, 401);
    await visitsWhere(t, v => v.event === 'download', 5);
    await visitsWhere(t, v => v.event === 'link-expired', 3);
    const lines = readVisits(t);
    const downloads = lines.filter(v => v.event === 'download');
    assert.equal(downloads.length, 5);
    for (const d of downloads) { assert.equal(d.file, 'zker-car-probe-0.1.0-7-debug.apk'); assert.equal(d.status, 200); }
    assert.equal(lines.filter(v => v.event === 'link-expired').length, 3);
    const raw = readFileSync(logPath(t), 'utf8');
    assert.ok(!raw.includes(realToken) && !raw.includes('BBBBBBBB') && !raw.includes('plainsecret'));
  } finally { s.child.kill(); t.done(); }
});

test('V-6: without CF headers the log has the socket ip and a null country; gate, 404 and sign-out events', async () => {
  const t = temporary(); const s = await start(t);
  try {
    await fetch(s.base + '/', {headers: html, redirect: 'manual'});
    const [gateLine] = await visitsWhere(t, v => v.event === 'gate');
    assert.match(gateLine.ip, /^(127\.0\.0\.1|::ffff:127\.0\.0\.1|::1)$/); assert.equal(gateLine.country, null);
    const cookie = await signIn(s.base);
    await fetch(s.base + '/nothing-here', {headers: {cookie}});
    await visitsWhere(t, v => v.event === 'not-found');
    await fetch(s.base + '/__site/logout', {method: 'POST', redirect: 'manual', headers: {cookie, 'sec-fetch-site': 'same-origin'}});
    await visitsWhere(t, v => v.event === 'signed-out');
  } finally { s.child.kill(); t.done(); }
});

test('V-7: a 400-character user agent is cut to 300 and every log line is one valid JSON line', async () => {
  const t = temporary(); const s = await start(t);
  try {
    await fetch(s.base + '/', {headers: {...html, 'user-agent': 'U'.repeat(400)}, redirect: 'manual'});
    await visitsWhere(t, v => v.ua && v.ua.length === 300);
    // A tab in a header and an encoded newline in the path must stay inside the JSON string
    // (a raw newline cannot reach the handler: Node reads it as the end of the header)
    const {port} = new URL(s.base);
    await new Promise(resolve => {
      const socket = require('node:net').connect(port, '127.0.0.1', () => socket.write('GET /a%0Abc HTTP/1.1\r\nHost: x\r\nUser-Agent: tab\there\r\nConnection: close\r\n\r\n'));
      socket.on('data', () => {}); socket.on('close', resolve);
    });
    await visitsWhere(t, v => v.ua === 'tab\there');
    const rows = readFileSync(logPath(t), 'utf8').split('\n');
    assert.equal(rows.pop(), '');
    assert.ok(rows.length >= 2);
    for (const row of rows) assert.doesNotThrow(() => JSON.parse(row));
  } finally { s.child.kill(); t.done(); }
});

test('V-8: an unwritable log folder leaves responses unaffected and gives exactly one warning', async () => {
  const t = temporary();
  const blocker = path.join(t.dir, 'blocker'); writeFileSync(blocker, 'a file where the log folder should be');
  const s = await start(t, {APK_SHARE_LOG_DIR: path.join(blocker, 'logs')});
  try {
    const cookie = await signIn(s.base);
    for (let i = 0; i < 3; i++) assert.equal((await fetch(s.base + '/', {headers: {cookie, ...html}})).status, 200);
    const direct = await fetch(s.base + '/zker-car-probe-0.1.0-7-debug.apk', {headers: {cookie}});
    assert.deepEqual(Buffer.from(await direct.arrayBuffer()), APK);
    await new Promise(resolve => setTimeout(resolve, 300));
    assert.equal((s.output().match(/Visit log not written/g) || []).length, 1);
  } finally { s.child.kill(); t.done(); }
});

test('V-9: at startup lines 31 days old are pruned and lines 29 days old are kept', async () => {
  const t = temporary();
  mkdirSync(path.join(t.dir, '.logs'));
  writeFileSync(logPath(t), visitLine(31, {ua: 'old'}) + visitLine(29, {ua: 'recent'}));
  const s = await start(t);
  try {
    assert.deepEqual(readVisits(t).map(v => v.ua), ['recent']);
  } finally { s.child.kill(); t.done(); }
});

test('V-10: a log over 5 MB is trimmed from the oldest end on the next write', async () => {
  const t = temporary();
  mkdirSync(path.join(t.dir, '.logs'));
  const filler = 'f'.repeat(1000);
  let big = '';
  for (let i = 0; i < 5400; i++) big += visitLine(1, {country: 'seq-' + String(i).padStart(5, '0'), ua: filler});
  assert.ok(big.length > 5 * 1024 * 1024);
  writeFileSync(logPath(t), big);
  const s = await start(t);
  try {
    await fetch(s.base + '/', {headers: html, redirect: 'manual'});
    await visitsWhere(t, v => v.event === 'gate');
    // The trim lands just after the append, so wait for the size with a deadline instead of a fixed sleep
    // (on Windows the rename can lose to our own read of the file; the next request trims again)
    for (let i = 0; i < 200 && statSync(logPath(t)).size > 5 * 1024 * 1024; i++) {
      await new Promise(resolve => setTimeout(resolve, 50));
      if (i % 20 === 19) await fetch(s.base + '/', {headers: html, redirect: 'manual'});
    }
    assert.ok(statSync(logPath(t)).size <= 5 * 1024 * 1024);
    const rows = readVisits(t);
    assert.ok(rows.length > 4000 && rows.length < 5400);
    assert.equal(rows[rows.length - 1].event, 'gate', 'newest line kept');
    assert.equal(rows.some(v => v.country === 'seq-00000'), false, 'oldest dropped');
    assert.equal(rows.some(v => v.country === 'seq-05399'), true, 'newest old line kept');
  } finally { s.child.kill(); t.done(); }
});

// A raw request, because fetch would normalize the path before it left
function rawRequest(base, requestLine, extra = '', body = '') {
  const {port} = new URL(base);
  return new Promise((resolve, reject) => {
    const socket = require('node:net').connect(port, '127.0.0.1', () => socket.write(`${requestLine} HTTP/1.1\r\nHost: x\r\n${extra}Connection: close\r\n\r\n${body}`));
    let data = '';
    socket.on('data', chunk => { data += chunk.toString('latin1'); });
    socket.on('error', reject);
    socket.on('close', () => resolve(Number(/^HTTP\/1\.1 (\d+)/.exec(data)[1])));
  });
}

test('V-12: a live token reached through odd path forms never reaches the log, and statuses are unchanged', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const cookie = await signIn(s.base);
    const forms = [
      ['/./d/T/f', 200], ['/d/../d/T/f', 200], ['http://x/d/T/f', 200],
      ['//d/T/f', 401], ['/d//T/f', 401], ['/%64/T/f', 401],
    ];
    const tokens = [];
    for (const [form, expected] of forms) {
      const {link} = await downloadLink(s.base, cookie);
      const [, , token, name] = link.split('/');
      tokens.push(token);
      const target = form.replace('/f', '/' + name).replace('T', token);
      assert.equal(await rawRequest(s.base, 'GET ' + target), expected, form);
    }
    await visitsWhere(t, v => v.event === 'link-expired' || v.status === 401);
    await new Promise(resolve => setTimeout(resolve, 300));
    const raw = readFileSync(logPath(t), 'utf8');
    for (const token of tokens) assert.ok(!raw.includes(token), 'log holds a live token');
  } finally { s.child.kill(); t.done(); }
});

test('V-16: no request form puts a live token or a path key in the log', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const cookie = await signIn(s.base);
    const forms = [
      ['GET', '/./d/T/f'], ['GET', '/d/../d/T/f'], ['GET', 'http://x/d/T/f'], ['GET', '//d/T/f'], ['GET', '/d//T/f'], ['GET', '/%64/T/f'],
      ['GET', '//d/T;x/apk'], ['HEAD', '//d/T;x/apk'], ['GET', '//d/T%2Fapk'], ['GET', '/x/T%2fy'], ['GET', '/d//T;x/apk'], ['GET', '/%64/T;x/apk'],
      ['GET', '/d/x/T.apk'], ['GET', '/T.apk'], ['GET', '/x/T~'], ['GET', '/d/ENC/f'],
    ];
    const tokens = [];
    for (const [method, form] of forms) {
      const {link} = await downloadLink(s.base, cookie);
      const [, , token, name] = link.split('/');
      const encoded = token.replace(/./g, c => '%' + c.charCodeAt(0).toString(16).padStart(2, '0'));
      tokens.push(token, encoded, encodeURIComponent(token));
      const target = form.replace('/f', '/' + name).replace('ENC', encoded).replace('T', token);
      await rawRequest(s.base, method + ' ' + target);
    }
    for (let i = 0; i < 100 && readVisits(t).length < forms.length + 1 + forms.length; i++) await new Promise(resolve => setTimeout(resolve, 50));
    await new Promise(resolve => setTimeout(resolve, 300));
    const raw = readFileSync(logPath(t), 'utf8');
    for (const token of tokens) assert.ok(!raw.includes(token), 'log holds a live token ' + token);
    for (const line of readVisits(t)) assert.equal('path' in line, false, 'path key on a line');
  } finally { s.child.kill(); t.done(); }
});

test('V-14: a download aborted after its first chunk gets done:false; finished responses carry no done', async () => {
  const t = temporary();
  writeFileSync(t.apk, Buffer.alloc(64 * 1024 * 1024, 1));
  const s = await start(t);
  try {
    const cookie = await signIn(s.base);
    const {link} = await downloadLink(s.base, cookie);
    const {port} = new URL(s.base);
    await new Promise(resolve => {
      const socket = require('node:net').connect(port, '127.0.0.1', () => socket.write(`GET ${link} HTTP/1.1\r\nHost: x\r\nConnection: close\r\n\r\n`));
      socket.once('data', () => { socket.destroy(); resolve(); });
    });
    const [line] = await visitsWhere(t, v => v.event === 'download');
    assert.equal(line.done, false);
    const gateLine = readVisits(t).find(v => v.event === 'signin-ok');
    assert.equal('done' in gateLine, false);
  } finally { s.child.kill(); t.done(); }
});

test('V-15: POST /./__site/login with the right password logs signin-ok', async () => {
  const t = temporary(); const s = await start(t);
  try {
    const body = new URLSearchParams({password: PASSWORD, next: '/'}).toString();
    const status = await rawRequest(s.base, 'POST /./__site/login', `Content-Type: application/x-www-form-urlencoded\r\nContent-Length: ${body.length}\r\n`, body);
    assert.equal(status, 303);
    const [line] = await visitsWhere(t, v => v.event === 'signin-ok');
    assert.equal('path' in line, false);
  } finally { s.child.kill(); t.done(); }
});

test('F8: release APK in build-info.json stays main download while same-version -debug.apk + build-info-debug.json appear only in collapsed list labeled (debug)', async () => {
  const rel = 'zker-hub-link-1.0.0-1000000.apk';
  const dbg = 'zker-hub-link-1.0.0-1000000-debug.apk';
  const prev = 'zker-hub-link-0.21.9-210900.apk';
  const t = builds([rel, dbg, prev], rel);
  writeFileSync(path.join(t.buildDir, 'build-info-debug.json'), JSON.stringify({apk: dbg, versionName: '1.0.0', debuggable: true, label: '1.0.0 (debug)'}));
  const s = await startBuilds(t);
  try {
    const {body} = await page(s, await signIn(s.base));
    assert.ok(body.includes(`Download ${rel}</button>`), 'main download is the release APK');
    assert.ok(!body.includes(`Download ${dbg}</button>`), 'debug APK is never the main download');
    assert.deepEqual(olderRows(body), [dbg, prev]);
    assert.ok(body.includes('Version 1.0.0, build 1000000 (debug)'), 'debug APK is labeled (debug) in the older list');
    assert.ok(body.includes('Version 0.21.9, build 210900</p>'), 'release APK in older list has no (debug) label');
  } finally { s.child.kill(); t.done(); }
});

test('M8, item 1: app/build was not touched by any test above', () => {
  assert.equal(snapshot(REAL_BUILD), REAL_BEFORE);
});
