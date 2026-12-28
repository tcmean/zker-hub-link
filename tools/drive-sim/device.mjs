// Everything done to the emulator and how a run ends (DECISIONS D23, D25). It goes through `exec`: adb alone (adb.mjs, D28),
// or a helper that also starts and stops emulators (emuExec here; D4, D7, D9).
import fs from 'node:fs';
import crypto from 'node:crypto';
import { spawn } from 'node:child_process';
import os from 'node:os';
import path from 'node:path';

export const PACKAGE = 'com.zkerhub.link';
export const DEVICE_DIR = '/data/local/tmp/sim';
const WAIT_S = 95;
const KILL_AFTER_MS = 10000; // how long the clean-up waits for a command of the run that is still going
const COMPAT_ID = '254662522';

/** The run's way to the emulator, after an interrupt. */
export class Interrupted extends Error {
  constructor() {
    super('interrupted');
  }
}

/** Lets node handle what arrived while it was busy, a Ctrl-C first of all. */
export const turn = () => new Promise((resolve) => setImmediate(() => setImmediate(resolve)));

/** The emulator has gone: the run ends as after an interrupt, with its own words. */
export class Gone extends Interrupted {
  constructor() {
    super();
    this.message = 'the emulator went away during the run';
  }
}

/** A test that forgets its pretend device must not reach a real one: under test, only a program in the temporary folder runs. */
export function mustNotBeReal(program) {
  if (process.env.NODE_TEST_CONTEXT && !path.resolve(program).startsWith(path.resolve(os.tmpdir()) + path.sep)) {
    throw new Error('a test must not reach the emulator');
  }
}

export const sha256 = (buf) => crypto.createHash('sha256').update(buf).digest('hex');

// Ctrl-C reaches the whole process group: the helper runs in its own, and is ended only when this tool says so.
// `kill` ends it at once; `timedOut` marks an end by this tool's own timer (D25).
/** The way through a helper: its commands are start, wait, stop, install and adb. */
export const emuExec = (emu) => async (args, { wait = WAIT_S, kill } = {}) => {
  mustNotBeReal(emu);
  return new Promise((resolve) => {
    const child = spawn(emu, args, { detached: true, stdio: ['ignore', 'pipe', 'pipe'], env: { ...process.env, EMU_WAIT: String(wait), EMU_ADB_TIMEOUT: String(wait) } });
    let out = '';
    let err = '';
    let timedOut = false;
    child.stdout.on('data', (d) => { out += d; });
    child.stderr.on('data', (d) => { err += d; });
    const end = (how) => {
      try {
        process.kill(-child.pid, how);
      } catch {
        // it has gone by itself
      }
    };
    const timer = setTimeout(() => {
      timedOut = true;
      end('SIGTERM');
    }, (wait + 15) * 1000);
    const killNow = () => end('SIGKILL');
    kill?.addEventListener('abort', killNow, { once: true });
    const done = (code) => {
      clearTimeout(timer);
      kill?.removeEventListener('abort', killNow);
      resolve({ code, out, err, timedOut });
    };
    child.on('error', (e) => { err += e.message; done(1); });
    child.on('close', (code) => done(code ?? 1));
  });
};

/** What a run leaves on the emulator, and what takes each away again: shell commands, or adb's own arguments. */
const LEFTOVERS = {
  processes: ["su 0 pkill -f '[r]un.sh' || true", "su 0 pkill -f '[P]lay /data' || true"],
  app: [`am force-stop ${PACKAGE}`, ['uninstall', PACKAGE]],
  // After the uninstall: Android keeps the override of an app that has gone
  compat: [`su 0 am compat reset ${COMPAT_ID} ${PACKAGE}`],
  folder: [`su 0 rm -rf ${DEVICE_DIR}`],
  mock: ['su 0 appops set android android:mock_location default'],
  stayawake: ['svc power stayon false', 'su 0 settings put global stay_on_while_plugged_in 0'],
};

// Prints what is still there. A question that gets no answer counts as "there"; "looked" says the look itself ran.
const LOOK = `su 0 sh -c '${[
  `[ ! -e ${DEVICE_DIR} ] || echo left:folder`,
  `if p=$(pm list packages ${PACKAGE}); then echo "$p" | grep -qx package:${PACKAGE} && echo left:app; else echo left:app; fi`,
  'if p=$(ps -A -o ARGS); then echo "$p" | grep -qE "[r]un[.]sh|[P]lay /data" && echo left:processes; else echo left:processes; fi',
  'p=$(appops get android android:mock_location) && [ -n "$p" ] && ! echo "$p" | grep -q allow || echo left:mock',
  'v=$(settings get global stay_on_while_plugged_in); [ "$v" = 0 ] || [ "$v" = null ] || echo left:stayawake',
  `if p=$(dumpsys platform_compat) && [ -n "$p" ]; then echo "$p" | grep ${COMPAT_ID} | grep -q ${PACKAGE} && echo left:compat; else echo left:compat; fi`,
  'echo looked',
].join('; ')}'`;

export function createDevice({ exec, avd = 'avd', sleep = (ms) => new Promise((r) => setTimeout(r, ms)), log = () => {}, killAfter = KILL_AFTER_MS } = {}) {
  let started = false; // the emulator is ours to stop
  let used = false; // the run sent it an adb command
  let closed = false;
  let unseen = false; // the clean-up found the emulator gone
  let other = false; // and another one under its name
  const going = new Set();
  const clean = (text) => String(text || '').split('\n').filter((l) => !/still (working|booting)/.test(l)).join('\n');
  const said = (r) => clean(r.out + (r.err || '')).trim();

  /**
   * The run's way to the emulator: closed for good after an interrupt, retries included. `note` sees the answer before
   * anyone else does, also the clean-up, which waits for the command.
   */
  async function call(args, note = () => {}, sent = () => {}) {
    await turn();
    if (closed) throw new Interrupted();
    if (args[0] === 'adb' || args[0] === 'install') used = true;
    sent();
    const kill = new AbortController();
    const answer = exec(args, { kill: kill.signal }).then((r) => {
      note(r);
      return r;
    });
    const entry = { kill, done: answer.catch(() => {}) };
    going.add(entry);
    try {
      const r = await answer;
      if (r.gone) throw new Gone();
      return r;
    } finally {
      going.delete(entry);
    }
  }

  async function adb(...args) {
    const r = await call(['adb', avd, ...args]);
    if (r.code !== 0) throw new Error(`adb ${args.join(' ').slice(0, 80)} failed (exit ${r.code}): ${said(r).slice(0, 200)}`);
    return clean(r.out);
  }
  const shell = (command) => adb('shell', command);
  const remoteSum = async (command) => (await shell(command).catch((e) => {
    if (e instanceof Interrupted) throw e;
    return '';
  })).trim().split(/\s+/)[0];

  /** The clean-up's own way: open whatever happened to the run. */
  const own = async (args) => {
    try {
      return await exec(args, {});
    } catch (e) {
      return { code: 1, out: '', err: e.message };
    }
  };

  async function remove(names) {
    for (const name of names) {
      for (const command of LEFTOVERS[name]) {
        const args = Array.isArray(command) ? command : ['shell', command];
        const r = await own(['adb', avd, ...args]);
        if (r.code !== 0 && !r.gone) log(`clean-up: ${args.join(' ')} failed (exit ${r.code}): ${said(r).slice(0, 200)}`);
      }
    }
  }

  async function look() {
    const r = await own(['adb', avd, 'shell', LOOK]);
    unseen = Boolean(r.gone);
    other = Boolean(r.other);
    const answered = r.code === 0 && /^looked$/m.test(r.out);
    return Object.keys(LEFTOVERS).filter((name) => !answered || new RegExp(`^left:${name}$`, 'm').test(r.out));
  }

  /** Takes everything away, looks, and looks once more 5 s later for what a cut-off command finished meanwhile. */
  async function removeAll() {
    await remove(Object.keys(LEFTOVERS));
    await remove(await look());
    await sleep(5000);
    let left = await look();
    if (left.length) {
      await remove(left);
      left = await look();
    }
    // Android writes these down late, and a stopped emulator would forget them
    await own(['adb', avd, 'shell', 'su 0 cmd appops write-settings']);
    await sleep(3000);
    await own(['adb', avd, 'shell', 'su 0 sync']);
    return left;
  }

  async function stop() {
    let r;
    for (let i = 0; i < 12; i++) {
      r = await own(['stop', avd]);
      // An emulator asked for a moment ago may not be listed yet
      if (r.code === 0 && !(i < 2 && /start was interrupted/.test(r.out))) break;
      await sleep(10000);
    }
    if (r.code !== 0) log(`clean-up: the emulator was not seen to stop (exit ${r.code}); stop it with the helper: stop ${avd}`);
    return r.code === 0;
  }

  return {
    shell,

    async start() {
      let already = false;
      const owner = (r) => {
        already = /^already (running|starting)/m.test(r.out);
        // Someone's running emulator, or a refusal that started nothing: not this run's to stop
        if (already || ([2, 24, 30].includes(r.code) && !/^started/m.test(r.out))) started = false;
      };
      // Ours from the moment it is asked for, however that ends
      let r = await call(['start', avd], owner, () => { started = true; });
      // The plain way's own words for what is wrong: nothing was changed
      if (r.refused) throw new Error(r.out);
      if (already) throw new Error(`the emulator is already running: nothing was touched (stop it first with the helper: stop ${avd})`);
      for (let i = 0; (r.code === 20 || r.timedOut) && i < 6; i++) r = await call(['wait', avd]);
      if (r.code !== 0) throw new Error(`the emulator did not start (exit ${r.code}): ${said(r).slice(0, 300)}`);
    },

    /** Closes the run's way; what is still going is left to end. */
    abort() {
      closed = true;
    },

    /** Installs the APK and stops the run unless the installed file is the one given. */
    async install(apk) {
      const want = sha256(fs.readFileSync(apk));
      await call(['adb', avd, 'uninstall', PACKAGE]);
      for (let attempt = 0; attempt < 3; attempt++) {
        await call(['install', avd, apk]);
        for (let check = 0; check < 4; check++) {
          if (await remoteSum(`sha256sum $(pm path ${PACKAGE} | cut -d: -f2)`) === want) return;
          await sleep(8000);
        }
      }
      throw new Error('the installed APK checksum differs from the file: nothing was driven');
    },

    async push(local, remote) {
      const want = sha256(fs.readFileSync(local));
      for (let attempt = 0; attempt < 3; attempt++) {
        await call(['adb', avd, 'push', local, remote]);
        if (await remoteSum(`sha256sum ${remote}`) === want) return;
      }
      throw new Error(`checksum of ${path.basename(local)} differs after copying it to the emulator`);
    },

    async pull(remote, local) {
      const want = await remoteSum(`sha256sum ${remote}`);
      for (let attempt = 0; attempt < 3; attempt++) {
        await call(['adb', avd, 'pull', remote, local]);
        if (fs.existsSync(local) && sha256(fs.readFileSync(local)) === want) return;
      }
      throw new Error(`checksum of ${remote} differs after copying it from the emulator`);
    },

    /**
     * The end of a run: waits for its last command, takes away what it put on the emulator and stops it. False if something
     * is left, or it was not seen to stop. Does nothing to an emulator this run did not take.
     */
    async cleanup() {
      closed = true;
      if (going.size) {
        const timer = setTimeout(() => going.forEach((c) => c.kill.abort()), killAfter);
        await Promise.all([...going].map((c) => c.done));
        clearTimeout(timer);
      }
      if (!started) return true;
      const left = used ? await removeAll() : [];
      const what = other ? 'another emulator is running under its name: nothing was removed there; could not check'
        : unseen ? 'the emulator is gone, could not check' : 'still left on the emulator';
      if (left.length) log(`clean-up: ${what}: ${left.join(', ')}`);
      const stopped = await stop();
      started = !stopped;
      return stopped && !left.length;
    },
  };
}
