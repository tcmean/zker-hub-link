// The end of a run (DECISIONS D23, D25): every moment by once, twice and an error, on a pretend emulator that keeps what is
// put on it and can finish a cut-off command late.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import zlib from 'node:zlib';
import crypto from 'node:crypto';
import { spawn, execFileSync } from 'node:child_process';
import { EventEmitter } from 'node:events';
import { createDevice } from './device.mjs';
import { main } from './drive.mjs';
import { driveApk } from './session.mjs';
import { png, cutSign, findSign } from './pictures.mjs';
import { signFrame, SHAPES } from './testmaps.mjs';

const tmp = () => fs.mkdtempSync(path.join(os.tmpdir(), 'drive-sim-'));
const sha = (data) => crypto.createHash('sha256').update(data).digest('hex');
const APK = path.join(tmp(), 'a.apk');
fs.writeFileSync(APK, 'apk bytes');
const PLAYER = path.join(tmp(), 'play.zip');
fs.writeFileSync(PLAYER, 'player');
const REFS = tmp();
for (const [name, frame] of [['sign-50.png', signFrame(SHAPES.five)], ['badge-1.png', signFrame(SHAPES.five, true)]]) {
  const cut = cutSign(frame, findSign(frame));
  fs.writeFileSync(path.join(REFS, name), png(cut.w, cut.h, cut.data));
}

/** What a tar of the drive's folder holds. */
function driveTar(local) {
  const dir = tmp();
  fs.mkdirSync(path.join(dir, 'drive'));
  fs.writeFileSync(path.join(dir, 'drive/width'), '400\n');
  fs.writeFileSync(path.join(dir, 'drive/log.txt'), 'drive still running\ndone\n');
  fs.writeFileSync(path.join(dir, 'drive/logcat.txt'), '');
  for (let t = 0; t < 10; t++) fs.writeFileSync(path.join(dir, `drive/${t * 1000}.gz`), zlib.gzipSync(signFrame(SHAPES.five).data));
  execFileSync('tar', ['cf', local, '-C', dir, 'drive']);
}

/** A pretend emulator behind a pretend emu. `hook(line, kill)` may answer a command itself. */
function pretend({ hook = () => null } = {}) {
  const on = { running: false, folder: false, app: false, processes: false, mock: false, stayon: false, compat: false };
  const calls = [];
  const files = new Map();
  const late = [];
  const left = () => ['folder', 'app', 'processes', 'mock', 'stayon', 'compat'].filter((k) => on[k]);

  /** What a command does to the emulator, and what it says. */
  function effect(args) {
    const line = args.join(' ');
    if (args[0] === 'start') on.running = true;
    if (args[0] === 'stop') on.running = false;
    if (args[0] === 'install') on.app = true;
    if (args[2] === 'uninstall') on.app = false;
    if (args[2] === 'push') { on.folder = true; files.set(args[4], sha(fs.readFileSync(args[3]))); }
    if (args[2] === 'pull') { driveTar(args[4]); files.set(args[3], sha(fs.readFileSync(args[4]))); }
    if (args[2] !== 'shell') return [0, ''];
    const c = args.slice(3).join(' ');
    if (c.includes('echo looked')) {
      const names = { folder: 'folder', app: 'app', processes: 'processes', mock: 'mock', stayon: 'stayawake', compat: 'compat' };
      return [0, `${left().map((k) => `left:${names[k]}\n`).join('')}looked\n`];
    }
    if (c.startsWith('sha256sum $(pm path')) return [0, `${on.app ? sha('apk bytes') : ''}  base.apk\n`];
    if (c.startsWith('sha256sum ')) {
      const remote = c.split(' ')[1];
      return [0, `${files.get(remote) ?? (remote.endsWith('.tar') ? sha(Buffer.alloc(0)) : '')}  ${remote}\n`];
    }
    if (c.includes('compat disable')) on.compat = true;
    if (c.includes('compat reset')) on.compat = false;
    if (c.includes('mock_location allow')) on.mock = true;
    if (c.includes('mock_location default')) on.mock = false;
    if (c.includes('stayon true')) on.stayon = true;
    if (c.includes('stayon false')) on.stayon = false;
    if (c.includes('mkdir')) on.folder = true;
    if (c.startsWith('su 0 rm -rf /data/local/tmp/sim') && !c.includes('sim/')) on.folder = false;
    if (c.includes('nohup sh')) { on.folder = true; on.processes = true; }
    if (c.includes('pkill') && c.includes('lay')) on.processes = false;
    if (c.startsWith('tail -1')) return [0, 'done\n'];
    // The tar's checksum is taken before it is pulled
    return [0, ''];
  }

  const exec = async (args, { kill } = {}) => {
    const line = args.join(' ');
    calls.push(line);
    const own = await hook(line, kill, { on, late, apply: () => effect(args) });
    if (own) return { out: '', ...own };
    if (args[2] === 'shell' && args.slice(3).join(' ').startsWith('sha256sum /data/local/tmp/sim/drive.tar')) driveTarSum();
    const [code, out] = effect(args);
    return { code, out };
  };
  // The tar as it lies on the emulator: pull writes the same bytes
  let tar = null;
  function driveTarSum() {
    if (!tar) { tar = path.join(tmp(), 'drive.tar'); driveTar(tar); }
    files.set('/data/local/tmp/sim/drive.tar', sha(fs.readFileSync(tar)));
  }
  const plain = effect;
  effect = (args) => {
    if (args[2] === 'pull') { driveTarSum(); fs.copyFileSync(tar, args[4]); return [0, '']; }
    return plain(args);
  };

  /** The pretend clock: the clean-up's waits are when a cut-off command finishes on the emulator. */
  const sleep = async () => { late.splice(0).forEach((f) => f()); };
  return { on, calls, exec, sleep, left };
}

const fixes = Array.from({ length: 10 }, () => ({ lat: 1.3, lon: 103.8, kmh: 40, heading: 0, limit: 50 }));
const expect = () => ({ limits: [{ value: 50, from: 0, to: 10 }], cameras: [], seconds: 10 });
const MAP = { id: 'm', files: { 'limits.bin': Buffer.from('l'), 'cameras.bin': Buffer.from('c') } };

/**
 * One whole run through main and the real session code. `moment`: a command line it happens at, or 'plan', 'judged' or
 * 'between'. `mode`: once, twice, error or none.
 */
async function run({ moment = null, mode = 'none', runs = 1, hook, extra, slow = false, killAfter = 40 } = {}) {
  const signals = new EventEmitter();
  const log = [];
  let done = false;
  let ownSleepFails = false;
  const signal = () => {
    signals.emit('SIGINT');
    if (mode === 'twice') signals.emit('SIGINT');
  };
  const emu = pretend({
    hook: async (line, kill, state) => {
      if (extra) {
        const own = await extra(line, kill, state, signal);
        if (own) return own;
      }
      if (done || !(moment instanceof RegExp) || !moment.test(line)) return null;
      done = true;
      // An error of the run: this command breaks. While driving a failed look is let pass, so the wait after it breaks
      if (mode === 'error' && /tail/.test(line)) return (ownSleepFails = true) && { code: 1 };
      if (mode === 'error') throw new Error('broken');
      signal();
      if (!slow) return null;
      // Still going when it is cut off; the emulator finishes it later
      await new Promise((resolve) => kill.addEventListener('abort', resolve, { once: true }));
      state.late.push(state.apply);
      return { code: 130 };
    },
  });
  const device = createDevice({ exec: emu.exec, sleep: emu.sleep, killAfter, log: (l) => log.push(l) });
  const failOrSignal = () => {
    if (mode === 'error') throw new Error('broken');
    signal();
  };
  const plan = async (opts, { say }) => {
    if (moment === 'plan') failOrSignal();
    return {
      runs: Array.from({ length: runs }, (_, i) => ({
        run: async (d) => {
          await driveApk(d, { apk: APK, maps: [MAP], fixes, expect, dir: tmp(), references: REFS, player: PLAYER, say,
            sleep: async () => { if (ownSleepFails) throw new Error('broken'); } });
          if (i === 0 && (moment === 'judged' || moment === 'between')) failOrSignal();
          return { text: 'report', code: 0 };
        },
      })),
    };
  };
  const code = await main(['--apk', APK, '--out', tmp()], { device, signals, plan, log: (l) => log.push(l) });
  // Whatever the run still had to say has been said
  await new Promise((r) => setTimeout(r, 20));
  return { code, emu, log, signals };
}

const installs = (calls) => calls.filter((c) => c.startsWith('install')).length;

function assertClean({ code, emu, log }, label = '') {
  assert.equal(code, 2, `${label}${log.join('\n')}`);
  assert.deepEqual(emu.left(), [], `${label}${emu.calls.join('\n')}`);
  assert.equal(emu.on.running, false, 'the emulator is stopped');
  const at = log.findIndex((l) => l.startsWith('interrupted'));
  if (at >= 0) assert.ok(!log.slice(at).some((l) => l.includes('driving')), log.join('\n'));
}

test('a run nothing ends is clean and all right', async () => {
  const { code, emu, log } = await run();
  assert.equal(code, 0, log.join('\n'));
  assert.deepEqual(emu.left(), []);
  assert.equal(emu.on.running, false);
});

const MOMENTS = [
  ['emu start going', /^start /],
  ['install going', /^install /],
  ['uninstall before the install', / uninstall com\.zkerhub\.link$/],
  ['settings going', /compat disable/],
  ['copying, first try', / push .*play\.zip$/],
  ['copying, between two files', / push .*cameras\.bin$/],
  ['run.sh being started', /nohup sh/],
  ['driving', /tail -1/],
  ['packing the pictures', /tar cf/],
  ['pulling the pictures', / pull /],
  ['reading pictures and judging', 'judged'],
];

for (const [name, moment] of MOMENTS) {
  for (const mode of ['once', 'twice', 'error']) {
    test(`${name}: ${mode}`, async () => {
      const r = await run({ moment, mode });
      assertClean(r);
      if (mode === 'error') assert.match(r.log.join('\n'), /could not run: broken/);
    });
  }
}

for (const mode of ['once', 'twice']) {
  test(`copying, a retry: ${mode}`, async () => {
    let pushes = 0;
    const r = await run({ extra: (line, kill, state, signal) => {
      if (!/ push .*play\.zip$/.test(line)) return null;
      if (++pushes === 2) signal();
      return { code: 1, out: 'broken' };
    } });
    assertClean(r);
    assert.equal(pushes, 2, 'no third try after the interrupt');
  });
}
test('copying, a retry: error', async () => {
  let pushes = 0;
  const r = await run({ extra: (line) => (/ push .*play\.zip$/.test(line) && ++pushes ? { code: 1, out: 'broken' } : null) });
  assertClean(r);
  assert.equal(pushes, 3);
});

for (const mode of ['once', 'twice', 'error']) {
  test(`before the emulator is asked for: ${mode}`, async () => {
    const r = await run({ moment: 'plan', mode });
    assert.equal(r.code, 2);
    assert.deepEqual(r.emu.calls, []);
  });

  test(`between the two APKs of --compare: ${mode}`, async () => {
    const r = await run({ moment: 'between', mode, runs: 2 });
    assertClean(r);
    assert.equal(installs(r.emu.calls), 1, 'the second is never installed');
  });

  test(`emu wait going: ${mode}`, async () => {
    const r = await run({ mode, extra: (line, kill, state, signal) => {
      if (line.startsWith('start ')) return { code: 20 };
      if (!line.startsWith('wait ')) return null;
      if (mode === 'error') return { code: 25, out: 'the emulator exited' };
      signal();
      return { code: 20 };
    } });
    assertClean(r);
    assert.ok(!r.emu.calls.some((c) => c.startsWith('adb') || c.startsWith('install')), 'nothing is put on it');
  });

  test(`emulator already running, not started here: ${mode}`, async () => {
    const r = await run({ mode, extra: (line, kill, state, signal) => {
      if (!line.startsWith('start ')) return null;
      if (mode !== 'error') signal();
      return { code: 0, out: 'already running: avd on emulator-5554 (nothing sent).\n' };
    } });
    assert.equal(r.code, 2);
    assert.deepEqual(r.emu.calls, ['start avd']);
  });
}

test('an emulator already starting is refused too', async () => {
  const r = await run({ extra: (line) => (line.startsWith('start ') ? { code: 0, out: 'already starting: avd (nothing sent).\n' } : null) });
  assert.equal(r.code, 2);
  assert.deepEqual(r.emu.calls, ['start avd']);
});

for (const mode of ['once', 'twice']) {
  test(`clean-up going: ${mode}, it goes on to its end`, async () => {
    const r = await run({ moment: /echo looked/, mode });
    assert.deepEqual(r.emu.left(), []);
    assert.equal(r.emu.on.running, false);
    assert.equal(r.emu.calls.at(-1), 'stop avd');
  });
}

for (const [name, moment] of [['install', /^install /], ['a copy', / push .*cameras\.bin$/], ['run.sh', /nohup sh/], ['settings', /compat disable/]]) {
  test(`${name} cut off after 10 s and finished late on the emulator is cleaned again`, async () => {
    const r = await run({ moment, mode: 'once', slow: true });
    assertClean(r);
  });
}

test('a command that ends by itself within the wait is not killed', async () => {
  let killed = false;
  const r = await run({ killAfter: 500, extra: async (line, kill, state, signal) => {
    if (!/^install /.test(line)) return null;
    kill.addEventListener('abort', () => { killed = true; });
    signal();
    await new Promise((resolve) => setTimeout(resolve, 30));
    return null;
  } });
  assertClean(r);
  assert.equal(killed, false);
});

const looks = (calls) => calls.filter((c) => c.includes('echo looked')).length;

test('a look that gets no answer is not "clean": one line, exit 2, stopped all the same', async () => {
  const r = await run({ extra: (line) => (line.includes('echo looked') ? { code: 12, out: 'timeout' } : null) });
  assert.equal(r.code, 2);
  assert.equal(r.log.filter((l) => /still left/.test(l)).length, 1, r.log.join('\n'));
  assert.equal(r.emu.calls.at(-1), 'stop avd');
});

test('what cannot be removed is named, exit 2', async () => {
  const r = await run({ extra: (line) => (line.endsWith('uninstall com.zkerhub.link') ? { code: 1, out: 'no' } : null) , moment: null });
  // The first uninstall of the run fails quietly; the app is there after it
  assert.equal(r.code, 2);
  assert.match(r.log.join('\n'), /still left on the emulator: app/);
});

test('two looks, the second 5 s later, then the settings are written down and the stop', async () => {
  const r = await run();
  assert.equal(looks(r.emu.calls), 2);
  const at = (s) => r.emu.calls.findLastIndex((c) => c.includes(s));
  assert.ok(at('echo looked') < at('write-settings') && at('write-settings') < at(' sync') && at(' sync') < at('stop '));
});

test('files were copied and status says it is not running: every step is still tried', async () => {
  const r = await run({ moment: /tail -1/, mode: 'once', extra: (line) => (line.startsWith('status ') ? { code: 17 } : null) });
  assertClean(r);
});

test('a start or wait the tool ended for time is waited for; a plain 130 is an error', async () => {
  let waits = 0;
  const slow = await run({ extra: (line) => {
    if (line.startsWith('start ')) return { code: 130, timedOut: true };
    if (line.startsWith('wait ')) return ++waits === 1 ? { code: 130, timedOut: true } : { code: 0, out: 'ready' };
    return null;
  } });
  assert.equal(slow.code, 0, slow.log.join('\n'));
  assert.equal(waits, 2);
  const plain = await run({ extra: (line) => (line.startsWith('start ') ? { code: 130 } : null) });
  assert.equal(plain.code, 2);
  assert.ok(!plain.emu.calls.some((c) => c.startsWith('wait ')));
});

// A real SIGINT while node is busy, to a real process (refuter 06, entry 10)
for (const [name, busyAt] of [['while planning', 'plan'], ['while reading pictures, before the next command', 'run']]) {
  test(`a real Ctrl-C ${name}: nothing more goes out`, async () => {
    const script = path.join(tmp(), 'busy.mjs');
    const here = (f) => JSON.stringify(new URL(f, import.meta.url).href);
    fs.writeFileSync(script, `
import { main } from ${here('drive.mjs')};
import { createDevice } from ${here('device.mjs')};
const busy = () => { process.stdout.write('BUSY\\n'); const end = Date.now() + 1500; while (Date.now() < end); };
const device = createDevice({ sleep: async () => {}, exec: async (args) => { process.stdout.write('CALL ' + args.join(' ') + '\\n'); return { code: 0, out: 'looked' }; } });
const plan = async () => {
  ${busyAt === 'plan' ? 'busy();' : ''}
  return { runs: [{ run: async (d) => { ${busyAt === 'run' ? "await d.shell('first'); busy(); await d.shell('second');" : ''} return { code: 0, text: '' }; } }] };
};
process.exit(await main(['--apk', ${JSON.stringify(APK)}, '--out', ${JSON.stringify(tmp())}], { device, plan }));
`);
    const child = spawn(process.execPath, [script], { stdio: ['ignore', 'pipe', 'inherit'] });
    let out = '';
    child.stdout.on('data', (d) => {
      out += d;
      if (d.includes('BUSY')) child.kill('SIGINT');
    });
    const code = await new Promise((resolve) => child.on('close', resolve));
    assert.equal(code, 2, out);
    const after = out.split('BUSY\n')[1];
    assert.doesNotMatch(after, busyAt === 'plan' ? /CALL start/ : /second/, out);
  });
}
