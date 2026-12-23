// The plain way to the emulator, through `adb` alone (DECISIONS D28): the person starts it, the tool never starts, stops or
// restarts it or the adb server. Same contract as emuExec (device.mjs): exec(args, { wait, kill }) -> { code, out, err }.
// `start` only reads, and refuses (`refused`, one line in `out`) anything but a ready emulator that nothing is left on.
import fs from 'node:fs';
import net from 'node:net';
import os from 'node:os';
import path from 'node:path';
import { spawn } from 'node:child_process';
import { PACKAGE, DEVICE_DIR, mustNotBeReal } from './device.mjs';
import { findTools } from './session.mjs';

/** The screen the reference pictures were made with: another one draws the sign differently. */
export const SCREEN = { size: '3200x2000', density: '320' };
const API = '34';
/** Time limits, in seconds. */
const LIMITS = { command: 95, copy: 300, read: 20 };
/** Which emulator this is (D29): both stay the same when it restarts; a serial is taken over by the next one. */
const WHO = 'getprop ro.boot.qemu.avd_name; settings get secure android_id';
const who = (r) => {
  const said = r.out.split('\n').slice(0, 2).map((l) => l.trim());
  return r.code === 0 && said.length === 2 && said.every((v) => v && v !== 'null') ? said.join(' ') : null;
};

/** `adb` of $ANDROID_HOME, else of ~/Android/Sdk, else of the PATH; null without one. */
export function findAdb(env = process.env) {
  const sdks = [env.ANDROID_HOME, path.join(env.HOME || os.homedir(), 'Android/Sdk')].filter(Boolean).map((s) => path.join(s, 'platform-tools'));
  const folders = [...sdks, ...(env.PATH || '').split(path.delimiter).filter(Boolean)];
  return folders.map((f) => path.resolve(f, 'adb')).find((f) => fs.existsSync(f) && fs.statSync(f).isFile()) ?? null;
}

/** Where the adb server listens, or null for a kind of socket that is not looked at. */
function serverAddress(env) {
  const socket = env.ADB_SERVER_SOCKET;
  if (socket) {
    const tcp = /^tcp:(?:(.*):)?(\d+)$/.exec(socket);
    return tcp ? { host: tcp[1] || '127.0.0.1', port: Number(tcp[2]) } : null;
  }
  return { host: env.ANDROID_ADB_SERVER_ADDRESS || '127.0.0.1', port: Number(env.ANDROID_ADB_SERVER_PORT || 5037) };
}

/** adb starts a server of its own when none listens, so that is looked at first. */
function listening(address) {
  if (!address) return Promise.resolve(true);
  return new Promise((resolve) => {
    const socket = net.connect({ host: address.host === 'localhost' ? '127.0.0.1' : address.host, port: address.port });
    const end = (yes) => {
      socket.destroy();
      resolve(yes);
    };
    socket.setTimeout(5000, () => end(false));
    socket.once('connect', () => end(true));
    socket.once('error', () => end(false));
  });
}

export function adbExec({ env = process.env, serial: wanted = null, limits = {} } = {}) {
  const adb = findAdb(env);
  const times = { ...LIMITS, ...limits };
  let serial = null; // fixed by `start`, on every command from then
  let known = null; // which emulator it was then
  let slow = 0; // commands in a row that ended by their time limit

  async function run(args, { wait = times.command, kill } = {}) {
    mustNotBeReal(adb);
    if (!await listening(serverAddress(env))) return { code: 1, out: '', err: 'the adb server is not running', noServer: true };
    if (kill?.aborted) return { code: 130, out: '', err: '' };
    return new Promise((resolve) => {
      // In its own process group: a Ctrl-C ends it only when this tool says so
      const child = spawn(adb, args, { detached: true, stdio: ['ignore', 'pipe', 'pipe'], env });
      let out = '';
      let err = '';
      let timedOut = false;
      child.stdout.on('data', (d) => { out += d; });
      child.stderr.on('data', (d) => { err += d; });
      const end = () => {
        try {
          process.kill(-child.pid, 'SIGKILL');
        } catch {
          // it has gone by itself
        }
      };
      const timer = setTimeout(() => {
        timedOut = true;
        end();
      }, wait * 1000);
      kill?.addEventListener('abort', end, { once: true });
      const done = (code) => {
        clearTimeout(timer);
        kill?.removeEventListener('abort', end);
        resolve({ code, out, err, timedOut });
      };
      child.on('error', (e) => { err += e.message; done(1); });
      child.on('close', (code) => done(code ?? 1));
    });
  }

  /** The reads before anything is changed: what is wrong and what to do, or null. */
  async function fault(kill) {
    if (!adb) return 'no adb: install the Android SDK Platform-Tools, or set ANDROID_HOME to your SDK';
    const tools = findTools(env);
    const missing = [
      !tools.javac && 'javac (install a JDK, 17 or later, and set JAVA_HOME)',
      !tools.d8 && `d8 (sdkmanager "build-tools;35.0.0", in ${tools.sdk})`,
      !tools.androidJar && `android.jar (sdkmanager "platforms;android-34", in ${tools.sdk})`,
    ].filter(Boolean);
    if (missing.length) return `missing: ${missing.join('; ')}: install what is named, or set ANDROID_HOME, then try again`;
    const listed = await run(['devices'], { wait: times.read, kill });
    if (listed.noServer) return `the adb server is not running: start your emulator, then run: "${adb}" start-server`;
    if (listed.code !== 0 || !/^List of devices attached/m.test(listed.out)) return `adb gives no answer: check what "${adb}" devices says`;
    const devices = listed.out.split('\n').map((l) => /^(\S+)\t(.+?)\s*$/.exec(l)).filter(Boolean).map((m) => ({ id: m[1], state: m[2] }));
    const all = devices.map((d) => `${d.id} (${d.state})`).join(', ') || 'none';
    if (wanted) {
      const found = devices.find((d) => d.id === wanted);
      if (!found) return `--serial ${wanted} is not listed (adb lists: ${all}): give one of those`;
      if (found.state !== 'device') return `${wanted} is ${found.state}: wait until adb lists it as "device", then try again`;
    } else {
      if (!devices.some((d) => d.state === 'device')) return `no device that is ready (adb lists: ${all}): start an emulator, or wait until it is listed as "device"`;
      if (devices.length > 1) return `several devices (${all}): give the emulator with --serial <id>`;
    }
    const id = wanted || devices[0].id;
    // null: the question got no answer
    const ask = async (command) => {
      const r = await run(['-s', id, 'shell', command], { wait: times.read, kill });
      return r.code === 0 ? r.out.trim() : null;
    };
    const fix = `"${adb}" -s ${id}`;

    if (await ask('getprop ro.boot.qemu') !== '1' && await ask('getprop ro.kernel.qemu') !== '1') {
      return `${id} is not an emulator: this tool never runs on a phone or a car; start an emulator and give it with --serial <id>`;
    }
    if (await ask('getprop sys.boot_completed') !== '1') return `${id} has not finished booting: wait and try again`;
    if (await ask('su 0 id -u') !== '0') return `\`su 0\` is not root on ${id}: use a system image of the kind "Google APIs", not "Google Play"`;
    const api = await ask('getprop ro.build.version.sdk');
    if (api !== API) return `${id} runs API ${api || 'unknown'}: use an emulator with API ${API}`;
    const [size, density] = [await ask('wm size'), await ask('wm density')];
    // An override is what the app is drawn with
    const value = (text, what) => new RegExp(`Override ${what}: (\\S+)`).exec(text ?? '')?.[1] ?? new RegExp(`Physical ${what}: (\\S+)`).exec(text ?? '')?.[1] ?? 'unknown';
    const screen = { size: value(size, 'size'), density: value(density, 'density') };
    if (screen.size !== SCREEN.size || screen.density !== SCREEN.density) {
      return `the screen of ${id} is ${screen.size} at density ${screen.density}, the reference pictures need ${SCREEN.size} at density ${SCREEN.density}: `
        + `run ${fix} shell wm size ${SCREEN.size} and ${fix} shell wm density ${SCREEN.density}`;
    }
    const installed = await ask(`pm list packages ${PACKAGE}`);
    if (installed === null) return `${id} does not say which apps it has: wait and try again`;
    if (installed.split('\n').some((l) => l.trim() === `package:${PACKAGE}`)) return `${PACKAGE} is installed on ${id}: remove it with: ${fix} uninstall ${PACKAGE}`;
    const folder = await ask(`[ -e ${DEVICE_DIR} ] && echo yes || echo no`);
    if (folder !== 'no') return `${DEVICE_DIR} exists on ${id}: remove it with: ${fix} shell su 0 rm -rf ${DEVICE_DIR}`;
    const me = who(await run(['-s', id, 'shell', WHO], { wait: times.read, kill }));
    if (!me) return `${id} does not say which emulator it is (ro.boot.qemu.avd_name and android_id): wait and try again`;
    serial = id;
    known = me;
    return null;
  }

  /** Null while the emulator of the start still answers to its serial; else why nothing may be sent. */
  async function away(kill) {
    const r = await run(['-s', serial, 'shell', WHO], { wait: times.read, kill });
    if (r.timedOut) slow++;
    const now = who(r);
    return now === known ? null : { code: 1, out: '', err: '', gone: true, other: now !== null };
  }

  return async (args, { kill } = {}) => {
    const [verb, , ...rest] = args;
    if (verb === 'start') {
      const why = await fault(kill);
      return why ? { code: 2, out: why, err: '', refused: true } : { code: 0, out: '', err: '' };
    }
    // The emulator is the person's: there is nothing to stop
    if (verb === 'stop') return { code: 0, out: '', err: '' };
    const command = verb === 'install' ? ['install', '-r', ...args.slice(2)] : rest;
    if (!serial || !['adb', 'install'].includes(verb)) return { code: 2, out: '', err: `not a command of this way: ${args.join(' ')}` };
    const copying = ['install', 'push', 'pull'].includes(command[0]);
    // Two time limits in a row: it hangs, and nothing more is sent
    if (slow >= 2) return { code: 1, out: '', err: '', gone: true };
    const lost = await away(kill);
    if (kill?.aborted) return { code: 130, out: '', err: '' };
    if (lost) return lost;
    const r = await run(['-s', serial, ...command], { wait: copying ? times.copy : times.command, kill });
    if (kill?.aborted) return r;
    slow = r.timedOut ? slow + 1 : 0;
    if (slow >= 2) r.gone = true;
    else if (r.code !== 0) {
      const after = await away(kill);
      if (after) Object.assign(r, { gone: true, other: after.other });
    }
    return r;
  };
}
