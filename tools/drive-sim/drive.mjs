// bash tools/drive-sim/drive.sh --apk <file> [--compare <file>] [--pack <zip> ...] [--route <points.csv>] [--out <folder>]
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { createDevice, emuExec, turn } from './device.mjs';
import { adbExec } from './adb.mjs';
import { loadPack, loadBundled } from './maps.mjs';
import { theme, cameraAlerts, mapChanges, changeFindings } from './rules.mjs';
import { autoRoute, pointsRoute, borderRoute, matchLimits, expectedLimits, CannotRun } from './route.mjs';
import { judge, report, exitCode } from './judge.mjs';
import { driveApk, renewReferences } from './session.mjs';

const USAGE = 'usage: drive.sh --apk <file> [--compare <file>] [--pack <region zip> ...] [--route <points.csv>] [--out <folder>] [--serial <id>]\n'
  + '       drive.sh --apk <file> --renew-references <folder>';
const REFERENCES = fileURLToPath(new URL('references', import.meta.url));
const THEME = new URL('../../app/src/com/zkerhub/link/app/Theme.java', import.meta.url);

const FLAGS = { '--apk': 'apk', '--compare': 'compare', '--pack': 'packs', '--route': 'route', '--out': 'out', '--renew-references': 'renew', '--serial': 'serial' };
const NEW_FOLDERS = ['out', 'renew'];

/** A folder that is written into must hold nothing: old pictures would be read as new ones (D11). */
function emptyOrNew(dir) {
  if (fs.existsSync(dir) && (!fs.statSync(dir).isDirectory() || fs.readdirSync(dir).length)) throw new CannotRun(`${dir} is not empty: give a new folder`);
}

export function parseArgs(argv) {
  const opts = { apk: null, compare: null, packs: [], route: null, out: null, renew: null, serial: null };
  for (let i = 0; i < argv.length; i += 2) {
    const [flag, value] = [argv[i], argv[i + 1]];
    const key = FLAGS[flag];
    if (!key || value === undefined) throw new CannotRun(USAGE);
    if (key === 'serial') {
      opts.serial = value;
      continue;
    }
    if (NEW_FOLDERS.includes(key)) emptyOrNew(value);
    else if (!fs.existsSync(value)) throw new CannotRun(`no such file: ${value}`);
    if (key === 'packs') opts.packs.push(path.resolve(value));
    else opts[key] = path.resolve(value);
  }
  if (!opts.apk) throw new CannotRun(USAGE);
  if (opts.packs.length > 2) throw new CannotRun('at most two packs (a border route)');
  if (opts.renew && (opts.compare || opts.packs.length || opts.route)) throw new CannotRun(USAGE);
  return opts;
}

/**
 * The way to the emulator (D28): adb alone, or a helper that starts and stops emulators when both of its variables are set.
 */
export function connect(opts, env) {
  const { DRIVE_SIM_EMU: helper, DRIVE_SIM_AVD: avd } = env;
  if (!helper !== !avd) throw new CannotRun('set both DRIVE_SIM_EMU and DRIVE_SIM_AVD, or neither');
  if (!helper) return { exec: adbExec({ env, serial: opts.serial }) };
  if (opts.serial) throw new CannotRun('--serial does not go with a helper (DRIVE_SIM_EMU)');
  if (!fs.existsSync(helper)) throw new CannotRun(`DRIVE_SIM_EMU: no such file: ${helper}`);
  return { exec: emuExec(path.resolve(helper)), avd };
}

/** lat,lon per line; lines that are not two numbers (a heading) are left out. */
export function parsePoints(text) {
  return text.split('\n').map((l) => l.split(',').slice(0, 2).map(Number)).filter((p) => p.length === 2 && p.every(Number.isFinite) && (p[0] || p[1]));
}

const cameraKey = (c) => `${c.id}`;
/** An alert of the route as the judge takes it; `id` says which camera it is. */
const cameraDue = (a) => ({ from: a.from, to: a.to, reach: a.reach, type: a.camera.type, id: String(a.camera.id) });

/**
 * What a drive over a border should show: the first map's limits and cameras until the app changes maps, the second's after.
 * switches: the app's choices with their second, as seen on the emulator.
 */
export function borderExpected(a, b, fixes, switches, K) {
  const at = switches.find((s) => s.id === b.id)?.t;
  const change = at === undefined ? fixes.length : Math.max(0, Math.ceil(at));
  const [first, second] = [matchLimits(a, fixes), matchLimits(b, fixes)];
  const driven = fixes.map((f, i) => (i < change ? first[i] : second[i]));
  const alerts = (map) => cameraAlerts(driven, map.cameras, K).map(cameraDue);
  const cameras = [
    ...alerts(a).filter((x) => x.from < change).map((x) => ({ ...x, to: Math.min(x.to, change) })),
    ...alerts(b).filter((x) => x.to >= change).map((x) => ({ ...x, from: Math.max(x.from, change) })),
  ];
  return { limits: expectedLimits(driven), cameras, seconds: fixes.length };
}

/** Everything that can be worked out before the emulator is touched: the route, and per APK what it should show. */
export function plan(opts, { out, say, references = REFERENCES, player, sleep }) {
  if (opts.renew) {
    return {
      runs: [{
        run: async (device) => {
          await renewReferences(device, { apk: opts.apk, folder: opts.renew, dir: out, player, sleep, say });
          return { text: `new reference pictures, to be checked by eye before they replace the committed ones: ${opts.renew}`, code: 0 };
        },
      }],
    };
  }
  const K = theme(fs.readFileSync(THEME, 'utf8'));
  const packs = opts.packs.map(loadPack);
  const border = packs.length === 2;
  const apks = [opts.apk, ...(opts.compare ? [opts.compare] : [])];
  const mapsFor = apks.map((apk) => (packs.length ? packs : [loadBundled(apk)]));
  const joined = (maps) => ({
    records: [...new Map(maps.flatMap((m) => m.records.map((r) => [`${r.id}:${r.nodes[0]}`, r]))).values()],
    cameras: [...new Map(maps.flatMap((m) => m.cameras.map((c) => [cameraKey(c), c]))).values()],
  });
  const first = joined(mapsFor[0]);
  let route;
  if (opts.route) route = pointsRoute(first, parsePoints(fs.readFileSync(opts.route, 'utf8')));
  else if (border) route = borderRoute(packs[0], packs[1]);
  else route = autoRoute(first, K);
  const name = packs.length ? packs.map((p) => p.id).join(' to ') : 'bundled map';
  say(`${name}: route of ${route.fixes.length} s${route.note ? ` (${route.note})` : ''}`);
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(path.join(out, 'route.csv'), route.fixes.map((f) => `${f.lat.toFixed(6)},${f.lon.toFixed(6)}`).join('\n') + '\n');

  return {
    runs: apks.map((apk, i) => {
      const map = i ? joined(mapsFor[i]) : first;
      // The second APK may carry another bundled map: the same road, its limits
      const fixes = i && !packs.length ? matchLimits(map, route.fixes) : route.fixes;
      const alone = () => ({
        limits: expectedLimits(fixes), seconds: fixes.length,
        cameras: cameraAlerts(fixes, map.cameras, K).map(cameraDue),
      });
      const expect = border ? (switches) => borderExpected(packs[0], packs[1], route.fixes, switches, K) : alone;
      const title = `${name}, ${path.basename(apk)}`;
      const dir = apks.length > 1 ? path.join(out, i ? 'compare' : 'apk') : out;
      return {
        expect,
        run: async (device) => {
          fs.mkdirSync(dir, { recursive: true });
          const seen = await driveApk(device, { apk, maps: packs, fixes: route.fixes, expect, dir, references, player, sleep, say });
          fs.writeFileSync(path.join(dir, 'expected.json'), JSON.stringify(seen.expected));
          fs.writeFileSync(path.join(dir, 'seen.json'), JSON.stringify(seen));
          const failures = [...seen.failures];
          let maps = '';
          if (border) {
            const changes = changeFindings(mapChanges(packs, route.fixes), seen.switches, packs[0].id);
            failures.push(...changes.failures);
            maps = changes.note + (route.crossing === undefined ? '' : `The route crosses the border at ${route.crossing} s.\n`);
          }
          const result = judge(seen.expected, seen.frames, failures);
          let text = report(result, title) + maps;
          if (route.note) text += `Route: ${route.note}.\n`;
          if (!map.cameras.length) text += 'This map has no cameras: no alert is expected.\n';
          fs.writeFileSync(path.join(dir, 'report.md'), text);
          return { text, code: exitCode(result) };
        },
      };
    }),
  };
}

const SIGNALS = ['SIGINT', 'SIGTERM', 'SIGHUP'];

export async function main(argv, deps = {}) {
  const log = deps.log || ((line) => console.log(line));
  const signals = deps.signals || process;
  let device = null;
  let code = 0;
  let out;
  let interrupted = false;
  let giveUp;
  const stopped = new Promise((_, reject) => { giveUp = reject; });
  stopped.catch(() => {});
  // Stays on to the end: a second Ctrl-C must not end the clean-up
  const onSignal = () => {
    if (interrupted) return log('still cleaning the emulator: wait');
    interrupted = true;
    log('interrupted: cleaning the emulator');
    device?.abort();
    giveUp(new CannotRun('interrupted'));
  };
  SIGNALS.forEach((s) => signals.on(s, onSignal));
  // What the run says: nothing more once it is interrupted
  const say = (line) => { if (!interrupted) log(line); };
  const work = async () => {
    const opts = parseArgs(argv);
    out = opts.out || path.join(os.homedir(), '.cache/zkl-drive/runs', new Date().toISOString().replace(/[:.]/g, '-'));
    const way = deps.device ? null : connect(opts, deps.env || process.env);
    const { runs } = await (deps.plan || plan)(opts, { out, say });
    // Planning and judging keep node busy: a Ctrl-C from then is taken here
    await turn();
    if (interrupted) return;
    device = deps.device || createDevice({ ...way, log, sleep: deps.sleep });
    await device.start();
    for (const r of runs) {
      const result = await r.run(device);
      await turn();
      if (interrupted) return;
      log(result?.text ?? '');
      code = Math.max(code, result?.code ?? 0);
    }
    log(`pictures and reports: ${out}`);
  };
  try {
    await Promise.race([work(), stopped]);
  } catch (e) {
    log(`could not run: ${e.message}`);
    code = 2;
  } finally {
    if (await device?.cleanup() === false) code = 2;
    SIGNALS.forEach((s) => signals.off(s, onSignal));
  }
  return code;
}

if (import.meta.url === pathToFileURL(process.argv[1] || '').href) process.exit(await main(process.argv.slice(2)));
