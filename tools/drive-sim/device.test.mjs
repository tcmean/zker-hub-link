import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { createDevice, emuExec } from './device.mjs';
import { main } from './drive.mjs';
import { deviceFile } from './session.mjs';

const tmp = () => fs.mkdtempSync(path.join(os.tmpdir(), 'drive-sim-'));
const file = (text = 'apk bytes') => {
  const f = path.join(tmp(), 'a.apk');
  fs.writeFileSync(f, text);
  return f;
};
const sha = (t) => crypto.createHash('sha256').update(t).digest('hex');

/** A pretend emu: records every call; `answer(line)` gives [code, out] for the ones that matter. */
function fake(answer = () => null) {
  const calls = [];
  return { calls, exec: async (args) => {
    const line = args.join(' ');
    calls.push(line);
    const [code, out] = answer(line) || [0, ''];
    return { code, out };
  } };
}

test('the installed APK must have the file\'s checksum', async () => {
  const f = fake((l) => (l.includes('pm path') ? [0, `${sha('other')}  /data/app/base.apk\n`] : null));
  const d = createDevice({ exec: f.exec, sleep: async () => {} });
  await assert.rejects(d.install(file()), /checksum/);
  assert.ok(!f.calls.some((c) => c.includes('run.sh')));
});

test('a matching checksum passes', async () => {
  const f = fake((l) => (l.includes('pm path') ? [0, `${sha('apk bytes')}  /data/app/base.apk\n`] : null));
  await createDevice({ exec: f.exec, sleep: async () => {} }).install(file());
});

test('an emulator that will not start is left alone', async () => {
  const f = fake((l) => (l.startsWith('start') ? [30, 'refused'] : null));
  const d = createDevice({ exec: f.exec, sleep: async () => {} });
  await assert.rejects(d.start(), /did not start/);
  await d.cleanup();
  assert.ok(!f.calls.some((c) => c.startsWith('stop') || c.includes('uninstall')), f.calls.join('\n'));
});

test('after an error the emulator is cleaned and stopped', async () => {
  const f = fake((l) => (l.includes('pm path') ? [0, 'x  y\n'] : null));
  const d = createDevice({ exec: f.exec, sleep: async () => {} });
  const logs = [];
  const apk = file();
  const code = await main(['--apk', apk], { device: d, plan: async () => ({ runs: [{ run: (dev) => dev.install(apk) }] }), log: (l) => logs.push(l) });
  assert.equal(code, 2);
  assert.ok(f.calls.some((c) => c.includes('uninstall com.zkerhub.link')));
  assert.ok(f.calls.some((c) => c.includes('rm -rf /data/local/tmp/sim')));
  assert.equal(f.calls.at(-1), 'stop avd');
  assert.match(logs.join('\n'), /checksum/);
});

test('one failing clean-up step does not stop the others', async () => {
  const f = fake((l) => (l.includes('uninstall') ? [1, 'no'] : null));
  const d = createDevice({ exec: f.exec, sleep: async () => {} });
  await d.start();
  await d.cleanup();
  assert.equal(f.calls.at(-1), 'stop avd');
});

test('exit 2 for a command that cannot be run', async () => {
  const log = () => {};
  const device = createDevice({ exec: fake().exec, sleep: async () => {} });
  assert.equal(await main([], { log, device }), 2);
  assert.equal(await main(['--apk', '/nonexistent.apk'], { log, device }), 2);
  assert.equal(await main(['--apk', file(), '--bogus'], { log, device }), 2);
  assert.equal(await main(['--apk', file(), '--pack', '/nonexistent.zip'], { log, device }), 2);
});

test('exit code of a whole run: 0 clean, 1 a finding', async () => {
  for (const [finding, want] of [[false, 0], [true, 1]]) {
    const f = fake();
    const d = createDevice({ exec: f.exec, sleep: async () => {} });
    const code = await main(['--apk', file(), '--out', tmp()], { device: d, log: () => {}, plan: async () => ({ runs: [{ run: async () => ({ text: '', code: finding ? 1 : 0 }) }] }) });
    assert.equal(code, want);
    assert.equal(f.calls.at(-1), 'stop avd');
  }
});

test('the files sent to the emulator are found in a folder whose path has spaces', () => {
  for (const name of ['Play.java', 'run.sh']) assert.ok(fs.existsSync(deviceFile(name)), deviceFile(name));
});

test('no test can reach the real emulator', async () => {
  await assert.rejects(emuExec('/usr/bin/true')(['list']), /must not reach the emulator/);
});
