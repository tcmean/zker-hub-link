// The plain way (DECISIONS D28): adb alone, on an emulator the person started. A pretend adb records what it is sent.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import net from 'node:net';
import os from 'node:os';
import path from 'node:path';
import zlib from 'node:zlib';
import crypto from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { EventEmitter } from 'node:events';
import { main } from './drive.mjs';
import { adbExec, findAdb } from './adb.mjs';
import { createDevice } from './device.mjs';
import { driveApk } from './session.mjs';
import { png, cutSign, findSign } from './pictures.mjs';
import { signFrame, SHAPES } from './testmaps.mjs';

const tmp = () => fs.mkdtempSync(path.join(os.tmpdir(), 'drive sim-'));
const sha = (data) => crypto.createHash('sha256').update(data).digest('hex');
const APK = path.join(tmp(), 'a.apk');
fs.writeFileSync(APK, 'apk bytes');

// Stands for the adb server: the tool only looks whether something listens there
const server = net.createServer((s) => s.end());
await new Promise((r) => server.listen(0, '127.0.0.1', r));
server.unref();
const PORT = server.address().port;

/** Runs in place of adb: answers from state.json beside it and writes down every command. */
function pretendAdb(dir) {
  const fs = require('node:fs');
  const path = require('node:path');
  const crypto = require('node:crypto');
  const at = path.join(dir, 'state.json');
  const s = JSON.parse(fs.readFileSync(at, 'utf8'));
  const args = process.argv.slice(2);
  fs.appendFileSync(path.join(dir, 'calls.jsonl'), `${JSON.stringify(args)}\n`);
  // Another emulator takes the serial: what was on the first is not on it
  if (s.swapAt && new RegExp(s.swapAt).test(args.slice(2).join(' '))) Object.assign(s, s.other, { swapAt: null });
  fs.appendFileSync(path.join(dir, 'reached.jsonl'), `${JSON.stringify([s.avd, args.slice(2).join(' ')])}\n`);
  const save = () => fs.writeFileSync(at, JSON.stringify(s));
  const end = (out, code = 0) => { save(); process.stdout.write(out); process.exit(code); };
  const sum = (data) => crypto.createHash('sha256').update(data).digest('hex');
  if (args[0] === 'devices') end(s.mute ? '' : `List of devices attached\n${s.devices.map((d) => `${d[0]}\t${d[1]}\n`).join('')}\n`, s.mute ? 1 : 0);
  const rest = args.slice(2);
  const line = rest.join(' ');
  if (s.vanishAt && new RegExp(s.vanishAt).test(line)) s.gone = true;
  if (s.gone) { process.stderr.write(`adb: device '${args[1]}' not found\n`); end('', 1); }
  if (line === 'get-state') end('device\n');
  if (rest[0] === 'install') { s.app = true; end('Success\n'); }
  if (rest[0] === 'uninstall') { const had = s.app; s.app = false; end(had ? 'Success\n' : 'Failure\n', had ? 0 : 1); }
  if (rest[0] === 'push') { s.folder = true; s.files[rest[2]] = sum(fs.readFileSync(rest[1])); end(''); }
  if (rest[0] === 'pull') { fs.copyFileSync(s.tar, rest[2]); end(''); }
  const c = rest.slice(1).join(' ');
  if (s.hang && new RegExp(s.hang).test(line)) return setTimeout(() => {}, 60000);
  if (c === 'getprop ro.boot.qemu.avd_name; settings get secure android_id') end(`${s.avd}\n${s.androidId}\n`, s.mutedId ? 1 : 0);
  const prop = /^getprop (\S+)$/.exec(c);
  if (prop) end(`${s.props[prop[1]] ?? ''}\n`);
  if (c === 'su 0 id -u') end(s.root ? '0\n' : '', s.root ? 0 : 1);
  if (c === 'wm size') end(s.size);
  if (c === 'wm density') end(s.density);
  if (c === 'pm list packages com.zkerhub.link') end(s.app ? 'package:com.zkerhub.link\n' : '');
  if (c.startsWith('[ -e /data/local/tmp/sim ]')) end(s.folder ? 'yes\n' : 'no\n');
  if (c.includes('echo looked')) end(`${s.app ? 'left:app\n' : ''}${s.folder ? 'left:folder\n' : ''}looked\n`);
  if (c.startsWith('sha256sum $(pm path')) end(`${s.app ? s.apkSum : ''}  base.apk\n`);
  if (c.startsWith('sha256sum ')) {
    const remote = c.split(' ')[1];
    end(`${remote.endsWith('.tar') ? sum(fs.readFileSync(s.tar)) : s.files[remote] ?? ''}  ${remote}\n`);
  }
  if (c.includes('mkdir')) s.folder = true;
  if (/^su 0 rm -rf \/data\/local\/tmp\/sim$/.test(c)) s.folder = false;
  if (c.startsWith('tail -1')) end('done\n');
  end('');
}

const EMULATOR = {
  devices: [['emulator-5554', 'device']],
  props: { 'ro.boot.qemu': '1', 'ro.kernel.qemu': '1', 'sys.boot_completed': '1', 'ro.build.version.sdk': '34' },
  root: true,
  size: 'Physical size: 2400x1274\nOverride size: 3200x2000\n',
  density: 'Physical density: 240\nOverride density: 320\n',
  app: false,
  folder: false,
  files: {},
  avd: 'first',
  androidId: '1111',
  apkSum: sha('apk bytes'),
};

/** A pretend SDK holding the pretend adb, and the environment that leads to it. */
function sdk(change = {}) {
  const root = tmp();
  const dir = path.join(root, 'platform-tools');
  fs.mkdirSync(dir);
  const adb = path.join(dir, 'adb');
  fs.writeFileSync(adb, `#!${process.execPath}\n(${pretendAdb})(require('node:path').dirname(process.argv[1]));\n`, { mode: 0o755 });
  fs.writeFileSync(path.join(dir, 'state.json'), JSON.stringify({ ...EMULATOR, ...change }));
  // What the app is built with, looked for before the emulator is touched
  const parts = { jar: 'platforms/android-34/android.jar', d8: 'build-tools/35.0.0/d8', javac: 'jdk/bin/javac' };
  for (const part of Object.values(parts)) {
    fs.mkdirSync(path.join(root, path.dirname(part)), { recursive: true });
    fs.writeFileSync(path.join(root, part), '');
  }
  const calls = () => (fs.existsSync(path.join(dir, 'calls.jsonl')) ? fs.readFileSync(path.join(dir, 'calls.jsonl'), 'utf8').trim().split('\n').map((l) => JSON.parse(l)) : []);
  const state = () => JSON.parse(fs.readFileSync(path.join(dir, 'state.json'), 'utf8'));
  const set = (next) => fs.writeFileSync(path.join(dir, 'state.json'), JSON.stringify({ ...state(), ...next }));
  const reached = () => fs.readFileSync(path.join(dir, 'reached.jsonl'), 'utf8').trim().split('\n').map((l) => JSON.parse(l));
  return { root, adb, calls, state, set, reached, parts, env: { JAVA_HOME: path.join(root, 'jdk'), ANDROID_HOME: root, HOME: root, PATH: '', ANDROID_ADB_SERVER_PORT: String(PORT) } };
}

/** Every command there is that changes nothing. */
const READS = [
  /^devices$/,
  /^-s \S+ get-state$/,
  /^-s \S+ shell getprop (ro\.boot\.qemu|ro\.kernel\.qemu|sys\.boot_completed|ro\.build\.version\.sdk)$/,
  /^-s \S+ shell su 0 id -u$/,
  /^-s \S+ shell wm (size|density)$/,
  /^-s \S+ shell pm list packages com\.zkerhub\.link$/,
  /^-s \S+ shell getprop ro\.boot\.qemu\.avd_name; settings get secure android_id$/,
  /^-s \S+ shell \[ -e \/data\/local\/tmp\/sim \] && echo yes \|\| echo no$/,
];
const onlyReads = (calls) => {
  for (const c of calls.map((a) => a.join(' '))) assert.ok(READS.some((r) => r.test(c)), `not a read: ${c}`);
};

/** A whole run through main; `work` is what the run itself does with the device. */
async function run(env, { argv = [], work = async () => {}, sleep = async () => {} } = {}) {
  const log = [];
  let ran = false;
  const plan = async () => ({ runs: [{ run: async (d) => { ran = true; await work(d); return { text: 'report', code: 0 }; } }] });
  const code = await main(['--apk', APK, '--out', tmp(), ...argv], { env, plan, sleep, signals: new EventEmitter(), log: (l) => log.push(l) });
  return { code, log, ran, text: log.join('\n') };
}

async function refused(a, says, argv) {
  const r = await run(a.env, { argv });
  assert.equal(r.code, 2, r.text);
  assert.equal(r.ran, false, 'nothing is driven');
  assert.equal(r.log.length, 1, `one line: ${r.text}`);
  assert.ok(!r.log[0].includes('\n'), r.log[0]);
  for (const s of says) assert.match(r.log[0], s);
  onlyReads(a.calls());
}

const props = (change) => ({ props: { ...EMULATOR.props, ...change } });

test('D28 row: no adb', async () => {
  const a = sdk();
  fs.rmSync(a.adb);
  await refused(a, [/no adb/, /ANDROID_HOME/]);
});

test('D28 row: adb gives no answer', async () => {
  await refused(sdk({ mute: true }), [/no answer/, /adb" devices/]);
});

test('D28 row: no adb server is started to ask it', async () => {
  const a = sdk();
  a.env.ANDROID_ADB_SERVER_PORT = '1';
  await refused(a, [/adb server is not running/, /adb" start-server/]);
  assert.deepEqual(a.calls(), []);
});

test('D28 row: no device', async () => {
  await refused(sdk({ devices: [] }), [/no device/, /start/]);
});

test('D28 row: only offline or unauthorized devices', async () => {
  await refused(sdk({ devices: [['emulator-5554', 'offline']] }), [/emulator-5554 \(offline\)/, /wait/]);
  await refused(sdk({ devices: [['R3C', 'unauthorized']] }), [/R3C \(unauthorized\)/]);
});

test('D28 row: one device, an emulator, is used', async () => {
  for (const change of [{}, props({ 'ro.boot.qemu': '' }), props({ 'ro.kernel.qemu': '' })]) {
    const a = sdk(change);
    const r = await run(a.env);
    assert.equal(r.code, 0, r.text);
    assert.equal(r.ran, true);
    onlyReads(a.calls());
  }
});

test('D28 row: several devices without --serial are listed', async () => {
  await refused(sdk({ devices: [['emulator-5554', 'device'], ['emulator-5556', 'device']] }), [/emulator-5554/, /emulator-5556/, /--serial/]);
});

test('D28 row: --serial not listed or not ready', async () => {
  await refused(sdk(), [/emulator-9/, /not listed/], ['--serial', 'emulator-9']);
  await refused(sdk({ devices: [['emulator-5554', 'offline']] }), [/emulator-5554 is offline/], ['--serial', 'emulator-5554']);
});

test('D28 row: not an emulator, with and without --serial', async () => {
  for (const change of [props({ 'ro.boot.qemu': '', 'ro.kernel.qemu': '' }), props({ 'ro.boot.qemu': '0', 'ro.kernel.qemu': '0' }), { props: {} }]) {
    for (const argv of [[], ['--serial', 'emulator-5554']]) {
      const a = sdk(change);
      await refused(a, [/not an emulator/, /--serial/], argv);
      assert.ok(!a.calls().some((c) => c.includes('su 0 id -u')), 'nothing is asked of a phone as root');
    }
  }
});

test('D28 row: not finished booting', async () => {
  await refused(sdk(props({ 'sys.boot_completed': '' })), [/booting/, /try again/]);
});

test('D28 row: su 0 is not root', async () => {
  await refused(sdk({ root: false }), [/not root/, /Google APIs/]);
});

test('D28 row: API other than 34', async () => {
  await refused(sdk(props({ 'ro.build.version.sdk': '35' })), [/API 35/, /API 34/]);
});

test('D28 row: another screen size or density', async () => {
  await refused(sdk({ size: 'Physical size: 1080x2400\n' }), [/1080x2400/, /3200x2000/, /wm size/]);
  await refused(sdk({ density: 'Physical density: 420\n' }), [/density 420/, /density 320/, /wm density/]);
  // The override is what counts
  await refused(sdk({ size: 'Physical size: 3200x2000\nOverride size: 2400x1274\n' }), [/2400x1274/]);
});

test('D28 row: the app is already installed', async () => {
  const a = sdk({ app: true });
  await refused(a, [/installed/, new RegExp(`"${a.adb}" -s emulator-5554 uninstall com\\.zkerhub\\.link`)]);
});

test('D28 row: the tool folder exists on the emulator', async () => {
  await refused(sdk({ folder: true }), [/\/data\/local\/tmp\/sim exists/, /-s emulator-5554 shell su 0 rm -rf \/data\/local\/tmp\/sim/]);
});

test('D28.2: one of the two helper variables alone is exit 2, and nothing is sent', async () => {
  for (const name of ['DRIVE_SIM_EMU', 'DRIVE_SIM_AVD']) {
    const a = sdk();
    const r = await run({ ...a.env, [name]: a.adb });
    assert.equal(r.code, 2);
    assert.match(r.text, /DRIVE_SIM_EMU and DRIVE_SIM_AVD/);
    assert.deepEqual(a.calls(), []);
  }
});

/** A pretend helper with the commands start, wait, stop, install, adb. */
function helper() {
  const dir = tmp();
  const emu = path.join(dir, 'helper');
  const calls = path.join(dir, 'calls.txt');
  fs.writeFileSync(emu, `#!${process.execPath}
const args = process.argv.slice(2);
require('node:fs').appendFileSync(${JSON.stringify(calls)}, args.join(' ') + '\\n');
if (args.join(' ').includes('echo looked')) process.stdout.write('looked\\n');
`, { mode: 0o755 });
  return { emu, calls: () => (fs.existsSync(calls) ? fs.readFileSync(calls, 'utf8').trim().split('\n') : []) };
}

test('D28.2: with both, the helper starts and stops the emulator, and adb is left to it', async () => {
  const a = sdk();
  const h = helper();
  const r = await run({ ...a.env, DRIVE_SIM_EMU: h.emu, DRIVE_SIM_AVD: 'my_avd' }, { work: (d) => d.shell('drive') });
  assert.equal(r.code, 0, r.text);
  assert.equal(h.calls()[0], 'start my_avd');
  assert.ok(h.calls().includes('adb my_avd shell drive'));
  assert.equal(h.calls().at(-1), 'stop my_avd');
  assert.deepEqual(a.calls(), []);
});

test('D28.2 and 28.3: --serial and a helper that is not there are refused', async () => {
  const h = helper();
  const both = { ...sdk().env, DRIVE_SIM_EMU: h.emu, DRIVE_SIM_AVD: 'my_avd' };
  const r = await run(both, { argv: ['--serial', 'emulator-5554'] });
  assert.equal(r.code, 2);
  assert.match(r.text, /--serial/);
  assert.deepEqual(h.calls(), []);
  const gone = await run({ ...both, DRIVE_SIM_EMU: path.join(tmp(), 'none') });
  assert.equal(gone.code, 2);
  assert.match(gone.text, /DRIVE_SIM_EMU/);
});

test('D28.3: adb comes from ANDROID_HOME, else ~/Android/Sdk, else the PATH', () => {
  const [named, home, onPath] = [sdk(), tmp(), sdk()];
  const inHome = path.join(home, 'Android/Sdk/platform-tools/adb');
  fs.mkdirSync(path.dirname(inHome), { recursive: true });
  fs.copyFileSync(named.adb, inHome);
  const env = { ANDROID_HOME: named.root, HOME: home, PATH: path.dirname(onPath.adb) };
  assert.equal(findAdb(env), named.adb);
  assert.equal(findAdb({ ...env, ANDROID_HOME: tmp() }), inHome);
  assert.equal(findAdb({ ...env, ANDROID_HOME: '', HOME: tmp() }), onPath.adb);
  assert.equal(findAdb({ ...env, ANDROID_HOME: '', HOME: tmp(), PATH: '' }), null);
});

test('D28.3: every command carries the serial chosen at the start', async () => {
  const a = sdk({ devices: [['emulator-5554', 'device'], ['emulator-5556', 'device']] });
  const r = await run(a.env, { argv: ['--serial', 'emulator-5556'], work: (d) => d.shell('drive') });
  assert.equal(r.code, 0, r.text);
  for (const c of a.calls().filter((x) => x[0] !== 'devices')) assert.deepEqual(c.slice(0, 2), ['-s', 'emulator-5556']);
});

test('D28.5: a run cleans the emulator and neither stops it nor touches the adb server', async () => {
  const a = sdk();
  const r = await run(a.env, { work: (d) => d.install(APK) });
  assert.equal(r.code, 0, r.text);
  assert.equal(a.state().app, false);
  const lines = a.calls().map((c) => c.join(' '));
  for (const step of ['uninstall com.zkerhub.link', 'rm -rf /data/local/tmp/sim', 'mock_location default', 'stayon false', 'compat reset', 'write-settings']) {
    assert.ok(lines.some((l) => l.includes(step)), step);
  }
  for (const l of lines) assert.doesNotMatch(l, /kill-server|start-server|reconnect|reboot| emu |^emu |^kill/);
});

const fixes = Array.from({ length: 10 }, () => ({ lat: 1.3, lon: 103.8, kmh: 40, heading: 0, limit: 50 }));
const expect = () => ({ limits: [{ value: 50, from: 0, to: 10 }], cameras: [], seconds: 10 });

function references() {
  const dir = tmp();
  for (const [name, frame] of [['sign-50.png', signFrame(SHAPES.five)], ['badge-1.png', signFrame(SHAPES.five, true)]]) {
    const cut = cutSign(frame, findSign(frame));
    fs.writeFileSync(path.join(dir, name), png(cut.w, cut.h, cut.data));
  }
  return dir;
}

function driveTar() {
  const dir = tmp();
  fs.mkdirSync(path.join(dir, 'drive'));
  fs.writeFileSync(path.join(dir, 'drive/width'), '400\n');
  fs.writeFileSync(path.join(dir, 'drive/log.txt'), 'drive still running\ndone\n');
  for (let t = 0; t < 10; t++) fs.writeFileSync(path.join(dir, `drive/${t * 1000}.gz`), zlib.gzipSync(signFrame(SHAPES.five).data));
  const tar = path.join(dir, 'drive.tar');
  execFileSync('tar', ['cf', tar, '-C', dir, 'drive']);
  return tar;
}

const player = path.join(tmp(), 'play.zip');
fs.writeFileSync(player, 'player');

for (const [name, vanishAt] of [['while installing', '^install '], ['while copying', '^push '], ['while driving', 'tail -1'], ['while pulling', '^pull '], ['during the clean-up', 'force-stop com.zkerhub.link$']]) {
  test(`D28.6: the emulator goes away ${name}: exit 2, and the clean-up ends and says what it could not check`, async () => {
    const a = sdk({ vanishAt, tar: driveTar() });
    const refs = references();
    const r = await run(a.env, { work: (d) => driveApk(d, { apk: APK, maps: [], fixes, expect, dir: tmp(), references: refs, player, sleep: async () => {} }) });
    assert.equal(r.code, 2, r.text);
    if (name !== 'during the clean-up') assert.match(r.text, /could not run: the emulator went away/);
    assert.match(r.text, /could not check.*app.*folder/);
    assert.ok(r.log.length < 8, r.text);
  });
}

test('D28.6: a command that fails on an emulator that is still there is not "gone"', async () => {
  const exec = adbExec({ env: sdk().env });
  assert.equal((await exec(['start', ''])).code, 0);
  const r = await exec(['adb', '', 'uninstall', 'com.zkerhub.link']);
  assert.equal(r.code, 1);
  assert.ok(!r.gone);
});

/** Another emulator under the same serial, with an app of the same name on it. */
const SECOND = { avd: 'second', androidId: '2222', app: true, folder: true, gone: false, vanishAt: null };
/** Not one changing command reached it, and its app and folder are still there. */
function untouched(a) {
  const there = a.reached().filter(([avd]) => avd === 'second').map(([, line]) => ['-s', 'emulator-5554', ...line.split(' ')]);
  assert.ok(there.length, 'it was looked at');
  onlyReads(there);
  assert.equal(a.state().app, true);
  assert.equal(a.state().folder, true);
}
const drive = (refs, sleep = async () => {}) => (d) => driveApk(d, { apk: APK, maps: [], fixes, expect, dir: tmp(), references: refs, player, sleep });
const ANOTHER = /another emulator is running under its name: nothing was removed there; could not check.*app.*folder/;

test('D29.1: another emulator under the same serial 6 s after the first went gets no changing command', async () => {
  const a = sdk({ vanishAt: 'tail -1', tar: driveTar() });
  // The clean-up's 5 s wait is when the second is ready
  const r = await run(a.env, { work: drive(references()), sleep: async () => { if (a.state().avd === 'first') a.set(SECOND); } });
  assert.equal(r.code, 2, r.text);
  assert.match(r.text, /could not run: the emulator went away/);
  assert.match(r.text, ANOTHER);
  untouched(a);
});

test('D29.1: another emulator between two polls gets no changing command', async () => {
  const a = sdk({ tar: driveTar() });
  // The wait between two looks at the log: no command ever fails
  const r = await run(a.env, { work: drive(references(), async () => a.set(SECOND)) });
  assert.equal(r.code, 2, r.text);
  assert.match(r.text, /could not run: the emulator went away/);
  assert.match(r.text, ANOTHER);
  untouched(a);
});

test('D29.1: another emulator in the middle of the clean-up gets no changing command', async () => {
  const a = sdk({ swapAt: 'force-stop com.zkerhub.link$', other: SECOND });
  const r = await run(a.env, { work: (d) => d.install(APK) });
  assert.equal(r.code, 2, r.text);
  assert.match(r.text, ANOTHER);
  // The command the swap happened at was the first one's: it had been sent
  const there = a.reached().filter(([avd]) => avd === 'second').map(([, line]) => line).slice(1);
  onlyReads(there.map((line) => ['-s', 'emulator-5554', ...line.split(' ')]));
  assert.equal(a.state().app, true);
});

test('D29.1: the same emulator, back during the clean-up, is cleaned', async () => {
  const a = sdk({ vanishAt: 'tail -1', tar: driveTar() });
  const r = await run(a.env, { work: drive(references()), sleep: async () => { a.set({ gone: false, vanishAt: null }); } });
  assert.equal(r.code, 2, r.text);
  assert.doesNotMatch(r.text, /could not check|still left/);
  assert.equal(a.state().app, false);
  assert.equal(a.state().folder, false);
});

test('D29.1: an emulator that does not say which one it is is refused', async () => {
  for (const change of [{ avd: '' }, { androidId: 'null' }, { androidId: '' }, { mutedId: true }]) {
    await refused(sdk(change), [/which emulator it is/]);
  }
});

test('D29.1: no answer to who is there, and the command is not sent', async () => {
  const a = sdk();
  const device = createDevice({ exec: adbExec({ env: a.env }), sleep: async () => {} });
  await device.start();
  a.set({ mutedId: true });
  await assert.rejects(device.shell('drive'), /went away/);
  assert.ok(!a.reached().some(([, line]) => line === 'shell drive'));
});

for (const [name, hang] of [['the whole emulator hangs', '.'], ['only what is sent hangs', '^(?!shell getprop ro\\.boot\\.qemu\\.avd_name)']]) {
  test(`D29.2: two time limits in a row and it counts as gone: ${name}`, async () => {
    const a = sdk();
    const log = [];
    const device = createDevice({ exec: adbExec({ env: a.env, limits: { read: 2, command: 2, copy: 2 } }), sleep: async () => {}, log: (l) => log.push(l) });
    // The checks have the usual time: they must pass
    await device.start();
    await device.shell('one');
    a.set({ hang });
    const before = a.reached().length;
    await assert.rejects(device.shell('two').then(() => device.shell('three')));
    assert.equal(await device.cleanup(), false);
    const sent = a.reached().slice(before).map(([, line]) => line);
    // Two that hang and nothing after the second; a read of who is there may stand before each
    const reads = (l) => l.startsWith('shell getprop ro.boot.qemu.avd_name');
    const hung = sent.filter((l) => new RegExp(hang).test(l));
    assert.equal(hung.length, 2, sent.join('\n'));
    assert.equal(sent.at(-1), hung[1], sent.join('\n'));
    assert.ok(sent.filter((l) => !reads(l)).length <= 2, sent.join('\n'));
    assert.match(log.join('\n'), /could not check.*app.*folder/);
  });
}

for (const [part, says] of [['javac', /javac.*JDK/], ['d8', /d8.*build-tools;/], ['jar', /android\.jar.*platforms;android-34/]]) {
  test(`D29.3: without ${part} nothing is asked of the emulator`, async () => {
    const a = sdk();
    fs.rmSync(path.join(a.root, a.parts[part]));
    await refused(a, [says]);
    assert.deepEqual(a.calls(), []);
  });
}

test('a test cannot reach a real adb', async () => {
  const a = sdk();
  const exec = adbExec({ env: a.env });
  const before = process.env.TMPDIR;
  // The pretend one now lies outside the temporary folder, as a real one does
  process.env.TMPDIR = tmp();
  try {
    await assert.rejects(exec(['start', '']), /must not reach/);
  } finally {
    if (before === undefined) delete process.env.TMPDIR;
    else process.env.TMPDIR = before;
  }
  assert.deepEqual(a.calls(), []);
});
