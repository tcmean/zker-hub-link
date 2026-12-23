// One APK on the emulator: install, make the reference pictures, drive the route, read the pictures.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import os from 'node:os';
import { fileURLToPath } from 'node:url';
import { execFileSync } from 'node:child_process';
import { PACKAGE, DEVICE_DIR, Interrupted } from './device.mjs';
import { calibration } from './maps.mjs';
import { frameFromRaw, findSign, digits, match, likeness, THRESHOLD, hasBadge, crop, strips, cutSign, png, loadReferences } from './pictures.mjs';

const here = path.dirname(fileURLToPath(import.meta.url));
export const deviceFile = (name) => path.join(here, 'device', name);

/** What the player is built with: the newest of each in the SDK, and javac; null for what is not there. */
export function findTools(env = process.env) {
  const sdk = env.ANDROID_HOME || path.join(env.HOME || os.homedir(), 'Android/Sdk');
  const last = (dir, file) => {
    const root = path.join(sdk, dir);
    if (!fs.existsSync(root)) return null;
    return fs.readdirSync(root).sort((a, b) => a.localeCompare(b, undefined, { numeric: true }))
      .map((v) => path.join(root, v, file)).filter((f) => fs.existsSync(f)).at(-1) ?? null;
  };
  const jdk = env.JAVA_HOME || '/usr/lib/jvm/java-21-openjdk-amd64';
  const javac = [path.join(jdk, 'bin'), ...(env.PATH || '').split(path.delimiter).filter(Boolean)]
    .map((dir) => path.join(dir, 'javac')).find((f) => fs.existsSync(f)) ?? null;
  return { sdk, javac, d8: last('build-tools', 'd8'), androidJar: last('platforms', 'android.jar') };
}

/** play.zip from device/Play.java, with the Android SDK's javac and d8. */
export function buildPlayer(work) {
  const { sdk, javac, d8, androidJar } = findTools();
  if (!javac || !d8 || !androidJar) throw new Error(`javac, d8 or android.jar is missing (Android SDK: ${sdk})`);
  const classes = path.join(work, 'classes');
  fs.mkdirSync(classes, { recursive: true });
  execFileSync(javac, ['--release', '17', '-classpath', androidJar, '-d', classes, deviceFile('Play.java')], { stdio: 'pipe' });
  const zip = path.join(work, 'play.zip');
  execFileSync(d8, ['--output', zip, ...fs.readdirSync(classes).filter((f) => f.endsWith('.class')).map((f) => path.join(classes, f))], { stdio: 'pipe' });
  return zip;
}

const xml = (entries) => `<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n${entries.join('\n')}\n</map>\n`;

/** Stored settings: no What's new page; with maps of our own, the bundled one off. */
export function prefs(maps) {
  const entries = ['<string name="last_seen_version">999.0.0</string>'];
  if (maps.length) entries.push('<boolean name="map_bundled_off" value="true" />', `<string name="map_active_id">${maps[0].id}</string>`);
  return xml(entries);
}

const routeCsv = (fixes) => fixes.map((f) => [f.lat.toFixed(6), f.lon.toFixed(6), (f.kmh / 3.6).toFixed(2), f.heading.toFixed(1)].join(',')).join('\n') + '\n';

async function setUp(device, work, player) {
  const root = (c) => device.shell(`su 0 sh -c '${c}'`);
  await root([
    `am compat disable 254662522 ${PACKAGE}`, 'appops set android android:mock_location allow', `appops set ${PACKAGE} SYSTEM_ALERT_WINDOW allow`,
    `pm grant ${PACKAGE} android.permission.ACCESS_FINE_LOCATION`, `pm grant ${PACKAGE} android.permission.ACCESS_COARSE_LOCATION`,
    'settings put secure location_mode 3', 'svc power stayon true', 'wm dismiss-keyguard',
    `rm -rf ${DEVICE_DIR}`, `mkdir -p ${DEVICE_DIR}`, `chmod 777 ${DEVICE_DIR}`,
  ].join('; '));
  await device.push(player || buildPlayer(work), `${DEVICE_DIR}/play.zip`);
  await device.push(deviceFile('run.sh'), `${DEVICE_DIR}/run.sh`);
}

/** Plays the fixes with these maps in the app. Returns { files: [{ t, file }], width, log, failures } under `dir`. */
async function play(device, { name, maps, fixes, dir, sleep, say }) {
  fs.mkdirSync(path.join(dir, 'maps'), { recursive: true });
  await device.shell(`su 0 sh -c 'rm -rf ${DEVICE_DIR}/maps; mkdir -p ${DEVICE_DIR}/maps; chmod 777 ${DEVICE_DIR}/maps'`);
  for (const map of maps) {
    await device.shell(`mkdir -p ${DEVICE_DIR}/maps/${map.id}`);
    for (const [file, data] of Object.entries(map.files)) {
      const local = path.join(dir, 'maps', `${map.id}-${file}`);
      fs.writeFileSync(local, data);
      await device.push(local, `${DEVICE_DIR}/maps/${map.id}/${file}`);
      fs.rmSync(local);
    }
  }
  for (const [file, text] of [['prefs.xml', prefs(maps)], ['route.csv', routeCsv(fixes)]]) {
    fs.writeFileSync(path.join(dir, file), text);
    await device.push(path.join(dir, file), `${DEVICE_DIR}/${file}`);
  }
  const longest = (fixes.length + 20) * 1000;
  await device.shell(`su 0 sh -c 'nohup sh ${DEVICE_DIR}/run.sh ${name} ${longest} > ${DEVICE_DIR}/${name}.out 2>&1 &'`);
  const deadline = Date.now() + longest + 240000;
  say(`${name}: driving, ${fixes.length} s`);
  for (;;) {
    await sleep(10000);
    const tail = await device.shell(`tail -1 ${DEVICE_DIR}/${name}/log.txt`).catch((e) => {
      if (e instanceof Interrupted) throw e;
      return '';
    });
    if (tail.trim() === 'done') break;
    if (Date.now() > deadline) throw new Error(`${name}: the drive did not finish in time`);
  }
  await device.shell(`su 0 sh -c 'cd ${DEVICE_DIR} && tar cf ${name}.tar ${name} && chmod 644 ${name}.tar'`);
  const tar = path.join(dir, `${name}.tar`);
  await device.pull(`${DEVICE_DIR}/${name}.tar`, tar);
  execFileSync('tar', ['xf', tar, '-C', dir]);
  fs.rmSync(tar);
  await device.shell(`su 0 rm -rf ${DEVICE_DIR}/${name} ${DEVICE_DIR}/${name}.tar`);

  const out = path.join(dir, name);
  const read = (f) => (fs.existsSync(path.join(out, f)) ? fs.readFileSync(path.join(out, f), 'utf8') : '');
  const log = read('log.txt');
  const failures = read('logcat.txt').split('\n').filter(Boolean).map((l) => l.slice(l.search(/ANR in|Process:/)));
  const files = fs.readdirSync(out).filter((f) => /^-?\d+\.gz$/.test(f)).map((f) => ({ t: parseInt(f, 10) / 1000, file: path.join(out, f) })).sort((a, b) => a.t - b.t);
  const driving = !log.includes('NO DRIVE') && !log.includes('NO GPS') && files.length > 0;
  // A crash or ANR is the finding; without one, a drive that is not there means the run could not be done
  if (!driving && !failures.length) throw new Error(`${name}: the drive was not running after the app was opened (${log.trim().split('\n').join(', ')})`);
  if (driving && !log.includes('drive still running') && !failures.length) failures.push('the drive stopped before the end of the route');
  // Which map the app had chosen, from which second of the drive
  const switches = [...log.matchAll(/^map (\S+) (-?\d+)$/gm)].map((m) => ({ id: m[1], t: Number(m[2]) / 1000 }));
  return { files, width: Number(read('width')), log, failures: failures.map((f) => `app crash or ANR: ${f}`), switches };
}

const load = (file, width) => frameFromRaw(zlib.gunzipSync(fs.readFileSync(file)), width);

const CAPTURE = 'the emulator\'s screen capture failed';

/** Reads each picture; `cells` are kept for the strips. A picture of nothing but zeros is a capture that failed. */
export function readPictures(run, refs, failed = false) {
  let last = null;
  return run.files.map(({ t, file }) => {
    const f = load(file, run.width);
    if (!failed && f.data.equals(Buffer.alloc(f.data.length))) throw new Error(`${CAPTURE}: a picture of nothing at ${Math.round(t)} s`);
    const sign = findSign(f);
    last = sign || last;
    const limit = sign ? match(digits(f, sign), refs.values) : null;
    const camera = sign ? hasBadge(f, sign, refs.badge) : null;
    return { t, limit, camera, image: crop(f, last || { cx: f.w - 90, cy: f.h / 2, r: 80 }) };
  });
}

function writeStrips(frames, expected, dir) {
  const cells = frames.map(({ t, limit, camera, image }) => {
    const now = expected.limits.findLast((l) => l.from <= t);
    return {
      time: `${Math.round(t)}`,
      expected: `${now?.value ?? '-'}${expected.cameras.some((c) => t >= c.from && t <= c.to) ? ' C' : ''}`,
      read: `${typeof limit === 'number' ? limit : '-'}${camera ? ' C' : ''}`,
      image,
    };
  });
  strips(cells).forEach((sheet, i) => fs.writeFileSync(path.join(dir, `strip-${i + 1}.png`), sheet));
}

const wait = (ms) => new Promise((r) => setTimeout(r, ms));

/**
 * The whole of one APK's run. `expect(switches)` says what the drive should have shown, given when the app changed maps.
 * Returns { frames, failures, switches, expected }.
 */
export async function driveApk(device, { apk, maps, fixes, expect, dir, references, player, sleep = wait, say = () => {} }) {
  fs.mkdirSync(dir, { recursive: true });
  const refs = loadReferences(references);
  say('installing the APK');
  await device.install(apk);
  await setUp(device, dir, player);
  const run = await play(device, { name: 'drive', maps, fixes, dir, sleep, say });
  // A crash is the finding; without one, too few pictures say nothing about the app
  if (!run.failures.length && run.files.length < fixes.length / 5) throw new Error(`${CAPTURE}: ${run.files.length} pictures in ${fixes.length} s`);
  const read = readPictures(run, refs, run.failures.length > 0);
  const expected = expect(run.switches);
  writeStrips(read, expected, dir);
  return { frames: read.map(({ t, limit, camera }) => ({ t, limit, camera })), failures: run.failures, switches: run.switches, expected };
}

/**
 * Drives the made-up calibration map with this APK and writes the reference pictures into `folder`, for a person to check by
 * eye. It never writes over the committed ones.
 */
export async function renewReferences(device, { apk, folder, dir, player, sleep = wait, say = () => {} }) {
  fs.mkdirSync(dir, { recursive: true });
  fs.mkdirSync(folder, { recursive: true });
  say('installing the APK');
  await device.install(apk);
  await setUp(device, dir, player);
  const cal = calibration();
  const run = await play(device, { name: 'cal', maps: cal.maps, fixes: cal.fixes, dir, sleep, say });
  if (run.failures.length) throw new Error(run.failures.join('; '));
  let badges = 0;
  const seen = {};
  for (const p of cal.plan) {
    const file = run.files.filter((f) => f.t >= p.from && f.t <= p.to).at(-1);
    if (!file) throw new Error(`${CAPTURE}: no picture of ${p.value ?? 'the camera'}`);
    const frame = load(file.file, run.width);
    const sign = findSign(frame);
    if (!sign) throw new Error(`the sign did not show ${p.value ?? 'with the camera'}`);
    const cut = cutSign(frame, sign);
    if (!p.camera) {
      const mask = digits(frame, sign);
      const same = Object.entries(seen).find(([, ref]) => mask && likeness(mask, ref) >= THRESHOLD);
      if (!mask || same) throw new Error(`the sign for ${p.value} ${mask ? `looks like ${same[0]}` : 'cannot be read'}`);
      seen[p.value] = mask;
    }
    fs.writeFileSync(path.join(folder, p.camera ? `badge-${++badges}.png` : `sign-${p.value}.png`), png(cut.w, cut.h, cut.data));
  }
  loadReferences(folder);
  return folder;
}
