// A whole run against a pretend emulator, and what the tool does with whatever ends it.
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import zlib from 'node:zlib';
import { EventEmitter } from 'node:events';
import { execFileSync } from 'node:child_process';
import { driveApk } from './session.mjs';
import { createDevice } from './device.mjs';
import { main, plan, parseArgs, borderExpected } from './drive.mjs';
import { png, cutSign, findSign } from './pictures.mjs';
import { encode as encodeLimits } from '../osm-limits/osm-limits.mjs';
import { encode as encodeCameras } from '../speed-cameras/cameras.mjs';
import { encodeBackground } from '../osm-limits/build-background.mjs';
import { signFrame, rec, road, K, SHAPES } from './testmaps.mjs';

const tmp = () => fs.mkdtempSync(path.join(os.tmpdir(), 'drive-sim-'));
const file = (data = 'apk bytes', name = 'a.apk') => {
  const f = path.join(tmp(), name);
  fs.writeFileSync(f, data);
  return f;
};

/** Reference pictures of a 50 and a 60, and the badge. */
function references() {
  const dir = tmp();
  const save = (name, f) => {
    const cut = cutSign(f, findSign(f));
    fs.writeFileSync(path.join(dir, name), png(cut.w, cut.h, cut.data));
  };
  save('sign-50.png', signFrame(SHAPES.five));
  save('sign-60.png', signFrame(SHAPES.seven));
  save('badge-1.png', signFrame(SHAPES.five, true));
  return dir;
}

/** A device whose drive leaves these pictures and this log. */
function pretend({ pictures, log = 'drive still running\ndone\n', logcat = '' }) {
  const calls = [];
  return {
    calls,
    install: async () => calls.push('install'),
    push: async () => {},
    shell: async (c) => {
      calls.push(c);
      return c.startsWith('tail') ? 'done' : '';
    },
    pull: async (remote, local) => {
      const dir = tmp();
      const name = path.basename(remote, '.tar');
      fs.mkdirSync(path.join(dir, name));
      fs.writeFileSync(path.join(dir, name, 'width'), '400\n');
      fs.writeFileSync(path.join(dir, name, 'log.txt'), log);
      fs.writeFileSync(path.join(dir, name, 'logcat.txt'), logcat);
      for (const [t, data] of pictures) fs.writeFileSync(path.join(dir, name, `${t * 1000}.gz`), zlib.gzipSync(data));
      execFileSync('tar', ['cf', local, '-C', dir, name]);
    },
  };
}

const fixes = Array.from({ length: 40 }, () => ({ lat: 1.3, lon: 103.8, kmh: 40, heading: 0, limit: 50 }));
const expect = () => ({ limits: [{ value: 50, from: 0, to: 40 }], cameras: [], seconds: 40 });
const shots = (shape, n = 20) => Array.from({ length: n }, (_, i) => [i * 2, signFrame(shape).data]);
const run = (device) => driveApk(device, { apk: 'x', maps: [], fixes, expect, dir: tmp(), references: references(), player: 'play.zip', sleep: async () => {} });

test('the pictures are read against the committed references, not ones the app under test draws', async () => {
  const device = pretend({ pictures: shots(SHAPES.seven) });
  const seen = await run(device);
  assert.equal(device.calls.filter((c) => c.includes('run.sh ')).length, 1, 'one drive and no calibration drive');
  assert.ok(seen.frames.every((f) => f.limit === 60));
});

test('a picture of nothing is a failed screen capture, not a finding', async () => {
  const pictures = [...shots(SHAPES.five), [39, Buffer.alloc(400 * 300 * 4)]];
  await assert.rejects(run(pretend({ pictures })), /screen capture failed/);
});

test('too few pictures are a failed screen capture', async () => {
  await assert.rejects(run(pretend({ pictures: shots(SHAPES.five, 7) })), /screen capture failed/);
  await run(pretend({ pictures: shots(SHAPES.five, 8) }));
});

test('a drive that was not running after the open ends the run', async () => {
  await assert.rejects(run(pretend({ pictures: shots(SHAPES.five), log: 'NO DRIVE\ndone\n' })), /not running/);
});

test('a drive that stops before the end is a finding, and so is a crash', async () => {
  assert.match((await run(pretend({ pictures: shots(SHAPES.five), log: 'done\n' }))).failures[0], /stopped before the end/);
  const crashed = await run(pretend({ pictures: [], logcat: 'E AndroidRuntime: Process: com.zkerhub.link, PID: 1\n' }));
  assert.match(crashed.failures[0], /crash or ANR: Process: com\.zkerhub/);
});

test('the map changes of the app are read with their second', async () => {
  const seen = await run(pretend({ pictures: shots(SHAPES.five), log: 'map sg 900\nmap my-peninsular 21500\ndrive still running\ndone\n' }));
  assert.deepEqual(seen.switches, [{ id: 'sg', t: 0.9 }, { id: 'my-peninsular', t: 21.5 }]);
});

test('over a border the first map counts until the app changes, the second after', () => {
  const a = { id: 'a', records: road(), cameras: [] };
  const b = { id: 'b', records: road().map((r) => ({ ...r, limit: r.limit + 5 })), cameras: [] };
  const north = Array.from({ length: 100 }, (_, i) => ({ lat: 1.3 + (i * 10 + 100) / 111195, lon: 103.8, heading: 0, kmh: 36 }));
  assert.deepEqual(borderExpected(a, b, north, [{ id: 'b', t: 40.2 }], K).limits.map((l) => [l.value, l.from]), [[70, 0], [75, 41], [65, 71]]);
  assert.deepEqual(borderExpected(a, b, north, [], K).limits.map((l) => l.value), [70, 60]);
});

/** A zip with stored entries, as much of one as readZip needs. */
function zip(entries) {
  const local = [];
  const central = [];
  let offset = 0;
  for (const [name, data] of Object.entries(entries)) {
    const head = Buffer.alloc(30);
    head.writeUInt16LE(name.length, 26);
    const entry = Buffer.alloc(46);
    entry.writeUInt32LE(data.length, 20);
    entry.writeUInt16LE(name.length, 28);
    entry.writeUInt32LE(offset, 42);
    local.push(head, Buffer.from(name), data);
    central.push(entry, Buffer.from(name));
    offset += 30 + name.length + data.length;
  }
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0);
  end.writeUInt16LE(Object.keys(entries).length, 10);
  end.writeUInt32LE(offset, 16);
  return Buffer.concat([...local, ...central, end]);
}

function apk(limit) {
  const way = { id: 1, tags: { highway: 'primary', maxspeed: String(limit) }, geometry: [{ lat: 1.3, lon: 103.8 }, { lat: 1.34, lon: 103.8 }] };
  return file(zip({
    'res/raw/limits.bin': encodeLimits([way], 20260101).buffer,
    'res/raw/sg_cameras.bin': encodeCameras([], { build: 20260101 }),
  }), `${limit}.apk`);
}

test('--compare: the second APK is judged by the limits of its own map', () => {
  const opts = parseArgs(['--apk', apk(60), '--compare', apk(80)]);
  const { runs } = plan(opts, { out: tmp(), say: () => {} });
  assert.deepEqual(runs.map((r) => r.expect([]).limits.map((l) => l.value)), [[60], [80]]);
});

test('a folder that holds anything is refused before the emulator is touched', async () => {
  const out = path.dirname(file('old picture', '1.gz'));
  const logs = [];
  let planned = false;
  assert.equal(await main(['--apk', file(), '--out', out], { device: createDevice({ exec: emu().exec }), plan: async () => (planned = true), log: (l) => logs.push(l) }), 2);
  assert.equal(planned, false);
  assert.match(logs.join('\n'), /not empty/);
  assert.equal(parseArgs(['--apk', file(), '--out', tmp()]).out.length > 0, true);
});

/** A pretend emu that records its calls; `answer(line, kill)` may give [code, out] or a promise of it. */
function emu(answer = () => null) {
  const calls = [];
  return { calls, exec: async (args, { kill } = {}) => {
    const line = args.join(' ');
    calls.push(line);
    const [code, out] = (await answer(line, kill)) || [0, ''];
    return { code, out };
  } };
}
const untilKilled = (kill) => new Promise((resolve) => kill.addEventListener('abort', () => resolve([130, ''])));

async function interrupted(answer, when) {
  const signals = new EventEmitter();
  const f = emu((line, kill) => when(line, signals) ?? answer(line, kill));
  const device = createDevice({ exec: f.exec, sleep: async () => {}, killAfter: 30 });
  const code = await main(['--apk', file()], { device, signals, log: () => {}, plan: async () => ({ runs: [{ run: (d) => d.shell('drive') }] }) });
  return { code, calls: f.calls, signals };
}

test('Ctrl-C while the emulator boots stops it, also while it is not listed yet', async () => {
  let stops = 0;
  const { code, calls } = await interrupted((line, kill) => {
    if (line.startsWith('start')) return untilKilled(kill);
    if (line.startsWith('status')) return [16, ''];
    if (line.startsWith('stop')) return ++stops < 3 ? [30, 'still starting'] : [0, 'stopped'];
    return null;
  }, (line, signals) => {
    if (line.startsWith('start')) setImmediate(() => signals.emit('SIGINT'));
  });
  assert.equal(code, 2);
  assert.equal(stops, 3);
  assert.ok(!calls.some((c) => c.startsWith('adb')), 'nothing is on an emulator that has not booted');
});

test('a second Ctrl-C does not end the clean-up', async () => {
  let held = false;
  const { code, calls, signals } = await interrupted(
    (line, kill) => (line.endsWith('shell drive') ? untilKilled(kill) : null),
    (line, sig) => {
      if (line.endsWith('shell drive') || line.includes('force-stop')) {
        // With nothing listening, a real process would be ended by the signal
        if (line.includes('force-stop')) held = sig.listenerCount('SIGINT') > 0;
        setImmediate(() => sig.emit('SIGINT'));
      }
    },
  );
  assert.equal(code, 2);
  assert.ok(held, 'the second Ctrl-C finds a handler');
  for (const step of ['uninstall', 'rm -rf /data/local/tmp/sim', 'mock_location default', 'stayon false', 'write-settings']) {
    assert.ok(calls.some((c) => c.includes(step)), step);
  }
  assert.equal(calls.at(-1), 'stop avd');
  assert.equal(signals.listenerCount('SIGINT'), 0);
});

test('a start that ends 30 after it started the emulator still stops it', async () => {
  const f = emu((line) => (line.startsWith('start') ? [30, 'started avd (gpu host).\n'] : null));
  const device = createDevice({ exec: f.exec, sleep: async () => {} });
  await assert.rejects(device.start(), /did not start/);
  await device.cleanup();
  assert.equal(f.calls.at(-1), 'stop avd');
});

/** A region pack on the road of apk(): its boxes reach up to latitude `north`. */
function packZip(id, south, north) {
  const way = { id: 1, tags: { highway: 'primary', maxspeed: '50' }, geometry: [{ lat: 1.3, lon: 103.8 }, { lat: 1.34, lon: 103.8 }] };
  return file(zip({
    'pack.json': Buffer.from(JSON.stringify({ id, coreBounds: [south, 103, north, 104], bounds: [south, 103, north, 104] })),
    'limits.bin': encodeLimits([way], 20260101).buffer,
    'cameras.bin': encodeCameras([], { build: 20260101 }),
    'mapbg.bin': Buffer.from(encodeBackground([], [])),
  }), `${id}.zip`);
}

async function overBorder(coreNorth, log) {
  const points = file('1.301,103.8\n1.304,103.8\n', 'points.csv');
  const opts = parseArgs(['--apk', file(), '--pack', packZip('aaa', 1.0, coreNorth), '--pack', packZip('bbb', 1.3025, 1.8), '--route', points]);
  const { runs } = plan(opts, { out: tmp(), say: () => {}, references: references(), player: 'play.zip', sleep: async () => {} });
  return runs[0].run(pretend({ pictures: shots(SHAPES.five, 60), log: `${log}drive still running\ndone\n` }));
}

test('over a border the report follows the app switching rule', async () => {
  const none = await overBorder(1.5, 'map aaa 900\n');
  assert.match(none.text, /no map change expected on this route/);
  assert.doesNotMatch(none.text, /FAIL/);
  assert.equal(none.code, 0);
  const missing = await overBorder(1.302, 'map aaa 900\n');
  assert.match(missing.text, /FAIL the app did not change to the map of bbb/);
  assert.equal(missing.code, 1);
});

test('a run past a camera writes what it expected and saw', async () => {
  const way = { id: 1, tags: { highway: 'primary', maxspeed: '50' }, geometry: [{ lat: 1.3, lon: 103.8 }, { lat: 1.34, lon: 103.8 }] };
  const pack = file(zip({
    'pack.json': Buffer.from(JSON.stringify({ id: 'cam', coreBounds: [1.0, 103, 1.5, 104], bounds: [1.0, 103, 1.5, 104] })),
    'limits.bin': encodeLimits([way], 20260101).buffer,
    'cameras.bin': encodeCameras([{ id: 7n, lat: 1.3025, lon: 103.8, type: 'fixed', bearing: null }], { build: 20260101 }),
    'mapbg.bin': Buffer.from(encodeBackground([], [])),
  }), 'cam.zip');
  const points = file('1.301,103.8\n1.304,103.8\n', 'points.csv');
  const out = tmp();
  const opts = parseArgs(['--apk', file(), '--pack', pack, '--route', points, '--out', out]);
  const { runs } = plan(opts, { out, say: () => {}, references: references(), player: 'play.zip', sleep: async () => {} });
  await runs[0].run(pretend({ pictures: shots(SHAPES.five, 60) }));
  const expected = JSON.parse(fs.readFileSync(path.join(out, 'expected.json'), 'utf8'));
  assert.equal(expected.cameras.length, 1);
  assert.equal(typeof expected.cameras[0].id, 'string');
  assert.match(fs.readFileSync(path.join(out, 'report.md'), 'utf8'), /\| camera \|/);
});
