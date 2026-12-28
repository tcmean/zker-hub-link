// The build number (Android versionCode) comes from versionName alone: app/version-code.sh.
// Run from anywhere: node --test tools/release/version-code.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const script = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../app/version-code.sh');
const code = name => spawnSync('bash', ['-c', 'source "$1"; version_code "$2"', 'x', script, name], { encoding: 'utf8' });

for (const [name, want] of [['0.20.78', '207800'], ['1.2.3', '1020300'], ['0.9.99', '99900'], ['0.0.12', '1200'], ['2.99.99', '2999900']]) {
  test(`${name} -> ${want}`, () => {
    const r = code(name);
    assert.equal(r.status, 0, r.stderr);
    assert.equal(r.stdout.trim(), want);
  });
}

for (const name of ['0.0.11', '0.0.0', '0.100.0', '1.2.100', '1.2', 'a.b.c', '1.2.3-x', '']) {
  test(`${JSON.stringify(name)} is refused`, () => {
    const r = code(name);
    assert.notEqual(r.status, 0);
    assert.equal(r.stdout.trim(), '');
    assert.match(r.stderr, /versionName/);
  });
}

// The last two digits count the builds of one version (R63): build=N in version.properties, 0 to 99, missing = 0.
const counted = (name, n) => spawnSync('bash', ['-c', 'source "$1"; version_code "$2" "$3"', 'x', script, name, n], { encoding: 'utf8' });
const count = text => {
  const file = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'build-count-')), 'version.properties');
  fs.writeFileSync(file, text);
  return spawnSync('bash', ['-c', 'source "$1"; build_count "$2"', 'x', script, file], { encoding: 'utf8' });
};

for (const [n, want] of [['0', '1010100'], ['1', '1010101'], ['99', '1010199']]) {
  test(`1.1.1 build ${n} -> ${want}`, () => {
    const r = counted('1.1.1', n);
    assert.equal(r.status, 0, r.stderr);
    assert.equal(r.stdout.trim(), want);
  });
}

test('a new version with the old count kept is allowed and larger than any build of the version before', () => {
  assert.equal(counted('1.1.2', '7').stdout.trim(), '1010207');
  assert.ok(Number(counted('1.1.2', '0').stdout) > Number(counted('1.1.1', '99').stdout));
});

for (const [text, want] of [['versionName=1.1.1\nbuild=0\n', '0'], ['versionName=1.1.1\nbuild=1\r\n', '1'], ['build=99\n', '99'], ['versionName=1.1.1\n', '0'], ['# build=5 in a comment\n', '0']]) {
  test(`${JSON.stringify(text)} counts ${want}`, () => {
    const r = count(text);
    assert.equal(r.status, 0, r.stderr);
    assert.equal(r.stdout.trim(), want);
  });
}

for (const value of ['100', 'x', '-1', '1.5', '', ' 3']) {
  test(`build=${JSON.stringify(value)} is refused`, () => {
    const r = count(`versionName=1.1.1\nbuild=${value}\n`);
    assert.notEqual(r.status, 0);
    assert.equal(r.stdout.trim(), '');
    assert.match(r.stderr, /build/);
  });
}
