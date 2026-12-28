// What the released 1.1.2 does with a map of limits above 150 (release-1-1-3 LC4): its own PackMeta, compiled from its commit.
// Run: node --test tools/maps/limits.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
/* The released 1.1.2. */
const RELEASED = 'ef35e461';
const jdk = [process.env.JAVA_HOME, '/usr/lib/jvm/java-21-openjdk-amd64'].find((d) => d && fs.existsSync(path.join(d, 'bin/javac')));
const androidJar = path.join(process.env.ANDROID_HOME || path.join(os.homedir(), 'Android/Sdk'), 'platforms/android-37.0/android.jar');
const has = spawnSync('git', ['-C', root, 'cat-file', '-e', `${RELEASED}^{commit}`]).status === 0;
const skip = (!has && `${RELEASED} is not in this repository`) || ((!jdk || !fs.existsSync(androidJar)) && 'no JDK or Android platform');

test('1.1.2 answers a pack of limitsFormat 5 with "App update required" and takes 4', { skip }, (t) => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'limits-test-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  const run = (cmd, args, opts) => {
    const r = spawnSync(cmd, args, { encoding: 'utf8', ...opts });
    assert.equal(r.status, 0, r.stderr);
    return r.stdout;
  };
  const tar = path.join(dir, 'src.tar');
  run('git', ['-C', root, 'archive', '-o', tar, RELEASED, 'app/src']);
  run('tar', ['-xf', tar, '-C', dir]);
  fs.mkdirSync(path.join(dir, 'main/com/zkerhub/link/app'), { recursive: true });
  const main = path.join(dir, 'main/com/zkerhub/link/app/Offered.java');
  fs.writeFileSync(main, `package com.zkerhub.link.app;
public class Offered {
    public static void main(String[] args) {
        for (int f : new int[] {4, 5}) {
            PackMeta m = PackMeta.parseManifest("{\\"schemaVersion\\":1,\\"packs\\":[{\\"id\\":\\"ae\\",\\"name\\":\\"UAE\\",\\"limitsFormat\\":" + f + "}]}").packs.get(0);
            System.out.print(m.formatSupported() + " ");
        }
    }
}
`);
  // What build.sh generates; the sources refer to it
  const gen = (rel, text) => {
    const file = path.join(dir, 'main/com/zkerhub/link', rel);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, text);
    return file;
  };
  const generated = [
    gen('app/AppBuild.java', 'package com.zkerhub.link.app; final class AppBuild { static final String LABEL = "x", CODE = "1"; static final boolean DEBUG = false; }'),
    gen('app/AppKeys.java', 'package com.zkerhub.link.app; final class AppKeys { static final String TOMTOM_KEY = ""; }'),
    gen('readings/BuildInfo.java', 'package com.zkerhub.link.readings; final class BuildInfo { static final String VERSION_NAME = "x", COMMIT = "x", LABEL = "x"; static final int VERSION_CODE = 1; static final boolean DIRTY = false; }'),
  ];
  const out = path.join(dir, 'out');
  run(path.join(jdk, 'bin/javac'), ['-nowarn', '-encoding', 'UTF-8', '-classpath', androidJar, '-sourcepath', path.join(dir, 'app/src'), '-d', out, main, ...generated]);
  assert.equal(run(path.join(jdk, 'bin/java'), ['-cp', `${out}:${androidJar}`, 'com.zkerhub.link.app.Offered']), 'true false ');
  // "not supported" is what the Maps page words this way
  assert.match(fs.readFileSync(path.join(dir, 'app/src/com/zkerhub/link/app/MapsPage.java'), 'utf8'), /!r\.formatSupported\(\)[\s\S]{0,300}App update required/);
});
