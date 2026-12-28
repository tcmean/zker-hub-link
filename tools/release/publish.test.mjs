// publish.sh: every check refuses, a wrong typed version stops before any push, dry-run never pushes or releases, the real
// path pushes then releases. Throwaway repos; fake `git push` and `gh` on PATH log to calls.log. Never touches GitHub.
// Run: node --test tools/release/publish.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const script = path.resolve(here, 'publish.sh');
const V = '1.2.3';
const APK = `zker-${V}.apk`;
const tmp = () => fs.mkdtempSync(path.join(os.tmpdir(), 'publish-test-'));
const run = (cmd, args, opts = {}) => spawnSync(cmd, args, { encoding: 'utf8', ...opts });
const git = (cwd, args) => { const r = run('git', args, { cwd }); assert.equal(r.status, 0, r.stderr); return r.stdout.trim(); };

// A source repo with the script, a fake export-public.sh, a build, a changelog; fake git/gh on PATH.
function setup({ mutate = () => {}, ghAuth = true, releaseExists = false } = {}) {
    const repo = tmp();
    const bin = tmp();
    git(repo, ['init', '-q', '-b', 'main']);
    fs.mkdirSync(path.join(repo, 'tools/release'), { recursive: true });
    fs.mkdirSync(path.join(repo, 'app/res/raw'), { recursive: true });
    fs.mkdirSync(path.join(repo, 'app/build'), { recursive: true });
    fs.copyFileSync(script, path.join(repo, 'tools/release/publish.sh'));
    fs.writeFileSync(path.join(repo, 'tools/release/export-public.sh'),
        '#!/usr/bin/env bash\necho "export $*" >> "$CALLS"\nmkdir -p "$1"\n[ -d "$1/.git" ] || exit 0\n' +
        'echo "$RANDOM$RANDOM" > "$1/${FAKE_EXPORT_FILE:-exported}"\n' +
        '[ "${FAKE_EXPORT:-}" != int ] || { kill -INT "$PPID"; exit 130; }\n' +
        '[ "${FAKE_EXPORT:-}" != fail ] || exit 1\n' +
        'git -C "$1" add -A && git -C "$1" -c user.name=t -c user.email=t@example.test commit -q -m export\n');
    fs.writeFileSync(path.join(repo, 'app/version.properties'), `versionName=${V}\n`);
    fs.writeFileSync(path.join(repo, 'app/res/raw/changelog.txt'),
        `## ${V}\nFixed\n- a thing\n\n## 1.2.2\nOld\n- older\n`);
    fs.writeFileSync(path.join(repo, 'app/build', APK), 'apk-bytes');
    fs.writeFileSync(path.join(repo, '.gitignore'), 'app/build/\n');
    git(repo, ['add', '-A']);
    git(repo, ['-c', 'user.name=t', '-c', 'user.email=t@example.test', 'commit', '-q', '-m', 'first']);
    const head = git(repo, ['rev-parse', 'HEAD']);
    const info = {
        versionName: V, commit: head.slice(0, 7), dirty: false, debuggable: false, apk: APK, bytes: 9,
        sha256: crypto.createHash('sha256').update('apk-bytes').digest('hex'),
    };
    const writeInfo = (o) => fs.writeFileSync(path.join(repo, 'app/build/build-info.json'), JSON.stringify(o, null, 4));
    writeInfo(info);
    // fake gh: logs, and answers auth / release view from env
    fs.writeFileSync(path.join(bin, 'gh'),
        '#!/usr/bin/env bash\necho "gh $*" >> "$CALLS"\n' +
        '[ "$1 $2" = "auth status" ] && exit "${FAKE_AUTH:-0}"\n' +
        // "release view --repo ..." (no tag) asks for the Latest release; FAKE_LATEST="" makes it fail
        '[ "$1 $2 $3" = "release view --repo" ] && { [ -n "${FAKE_LATEST-v1.2.1}" ] || exit 1; echo "${FAKE_LATEST-v1.2.1}"; exit 0; }\n' +
        '[ "$1 $2" = "release view" ] && exit "${FAKE_VIEW:-1}"\n' +
        // keep what would be uploaded: the APK under its uploaded name, and the notes
        '[ "$1 $2" = "release create" ] && { mkdir -p "$CALLS.seen"; cp "$4" "$CALLS.seen/"; cp "${10}" "$CALLS.seen/notes"; }\nexit 0\n', { mode: 0o755 });
    // fake git: swallows push, passes everything else to the real git
    const realGit = run('which', ['git']).stdout.trim();
    fs.writeFileSync(path.join(bin, 'git'),
        `#!/usr/bin/env bash\nfor a in "$@"; do if [ "$a" = push ]; then echo "git $*" >> "$CALLS"; exit "\${FAKE_PUSH:-0}"; fi; done\nexec ${realGit} "$@"\n`,
        { mode: 0o755 });
    mutate({ repo, info, writeInfo, head });
    const calls = path.join(bin, 'calls.log');
    fs.writeFileSync(calls, '');
    const env = { ...process.env, PATH: `${bin}:${process.env.PATH}`, CALLS: calls,
        FAKE_AUTH: ghAuth ? '0' : '1', FAKE_VIEW: releaseExists ? '0' : '1' };
    const publish = (args = [], input = '', extra = {}) =>
        run('bash', [path.join(repo, 'tools/release/publish.sh'), ...args], { env: { ...env, ...extra }, input });
    const log = () => fs.readFileSync(calls, 'utf8').split('\n').filter(Boolean);
    return { repo, publish, log, seen: `${calls}.seen` };
}

const refuses = (name, opts, pattern) => test(`refuses: ${name}`, () => {
    const s = setup(opts);
    const r = s.publish(['--dest', tmp()], `${V}\n`);
    assert.notEqual(r.status, 0);
    assert.match(r.stderr, pattern);
    assert.deepEqual(s.log().filter((l) => /^(export|git)/.test(l) || l.startsWith('gh release create')), []);
});

refuses('a dirty work tree', { mutate: ({ repo }) => fs.writeFileSync(path.join(repo, 'stray'), 'x') }, /dirty/);
refuses('no build-info', { mutate: ({ repo }) => fs.rmSync(path.join(repo, 'app/build/build-info.json')) }, /missing/);
refuses('build of another commit', { mutate: ({ info, writeInfo }) => writeInfo({ ...info, commit: 'abcdef0' }) }, /commit/);
refuses('a dirty build', { mutate: ({ info, writeInfo }) => writeInfo({ ...info, dirty: true }) }, /dirty/);
refuses('a debuggable build', { mutate: ({ info, writeInfo }) => writeInfo({ ...info, debuggable: true }) }, /debuggable/);
refuses('missing debuggable field', { mutate: ({ info, writeInfo }) => { const { debuggable, ...rest } = info; writeInfo(rest); } }, /debuggable/);
refuses('a -debug.apk filename', {
    mutate: ({ repo, info, writeInfo }) => {
        const dbg = `zker-${V}-debug.apk`;
        fs.writeFileSync(path.join(repo, 'app/build', dbg), 'apk-bytes');
        writeInfo({ ...info, apk: dbg });
    },
}, /debug build/);
refuses('AndroidManifest.xml with debuggable=true', {
    mutate: ({ repo, info, writeInfo }) => {
        fs.writeFileSync(path.join(repo, 'app/AndroidManifest.xml'), '<manifest><application android:debuggable="true"/></manifest>\n');
        git(repo, ['add', '-A']);
        git(repo, ['-c', 'user.name=t', '-c', 'user.email=t@example.test', 'commit', '-q', '-m', 'manifest']);
        writeInfo({ ...info, commit: git(repo, ['rev-parse', '--short=7', 'HEAD']) });
    },
}, /debuggable="true"/);
refuses('a missing APK', { mutate: ({ repo }) => fs.rmSync(path.join(repo, 'app/build', APK)) }, /not in app\/build/);
refuses('a wrong sha256', { mutate: ({ info, writeInfo }) => writeInfo({ ...info, sha256: '0'.repeat(64) }) }, /sha256/);
refuses('a build of another version', { mutate: ({ info, writeInfo }) => writeInfo({ ...info, versionName: '9.9.9' }) }, /version/);
refuses('no changelog section', {
    mutate: ({ repo }) => {
        fs.writeFileSync(path.join(repo, 'app/res/raw/changelog.txt'), '## 1.2.2\nOld\n');
        git(repo, ['add', '-A']);
        git(repo, ['-c', 'user.name=t', '-c', 'user.email=t@example.test', 'commit', '-q', '-m', 'c']);
        const info = JSON.parse(fs.readFileSync(path.join(repo, 'app/build/build-info.json'), 'utf8'));
        info.commit = git(repo, ['rev-parse', '--short=7', 'HEAD']);
        fs.writeFileSync(path.join(repo, 'app/build/build-info.json'), JSON.stringify(info));
    },
}, /changelog/);
refuses('gh not logged in', { ghAuth: false }, /not logged in/);
refuses('the release already exists', { releaseExists: true }, /already exists/);

test('a wrong typed version stops before any export or push', () => {
    const s = setup();
    const r = s.publish(['--dest', tmp()], 'nope\n');
    assert.notEqual(r.status, 0);
    assert.deepEqual(s.log().filter((l) => /^(export|git)/.test(l) || l.startsWith('gh release create')), []);
});

test('dry-run exports to a temporary folder, asks nothing, never pushes or releases', () => {
    const s = setup();
    const dest = path.join(tmp(), 'public');
    const r = s.publish(['--dry-run', '--dest', dest]);
    assert.equal(r.status, 0, r.stderr);
    assert.match(r.stdout, /Would run: git -C .* push origin main/);
    assert.match(r.stdout, /Would run: gh release create v1\.2\.3/);
    const log = s.log();
    assert.equal(log.filter((l) => l.startsWith('export')).length, 1);
    assert.ok(!log.find((l) => l.startsWith('export')).includes(dest));
    assert.deepEqual(log.filter((l) => l.startsWith('git ') || l.startsWith('gh release create')), []);
    assert.equal(fs.existsSync(dest), false);
});

test('the real path exports, pushes, then creates the release', () => {
    const s = setup();
    const dest = path.join(tmp(), 'public');
    const r = s.publish(['--dest', dest], `${V}\n`);
    assert.equal(r.status, 0, r.stderr);
    const log = s.log().filter((l) => !l.startsWith('gh auth') && !l.startsWith('gh release view'));
    assert.equal(log.length, 3, log.join('\n'));
    assert.match(log[0], new RegExp(`^export ${dest} --name tcmean --email 5118651\\+tcmean@users\\.noreply\\.github\\.com --message Zker Hub Link ${V}$`));
    assert.equal(log[1], `git -C ${dest} push origin main`);
    assert.match(log[2], new RegExp(`^gh release create v${V} .*/app/build/${APK} --repo tcmean/zker-hub-link --title Zker Hub Link ${V} --notes-file \\S+ --target main$`));
});

test('--no-release pushes but creates no release', () => {
    const s = setup({ releaseExists: true });
    const dest = path.join(tmp(), 'public');
    const r = s.publish(['--dest', dest, '--no-release'], `${V}\n`);
    assert.equal(r.status, 0, r.stderr);
    const log = s.log();
    assert.ok(log.includes(`git -C ${dest} push origin main`));
    assert.equal(log.filter((l) => l.startsWith('gh release create')).length, 0);
});

// ---- F8: build-info.json (release) vs build-info-debug.json (--debug) ----
test('F8: release then debug on same commit -> dry-run passes, names release APK, notes debug APK not published', () => {
    const dbg = `zker-hub-link-${V}-1020300-debug.apk`;
    const s = setup({
        mutate: ({ repo, head }) => {
            fs.writeFileSync(path.join(repo, 'app/build', dbg), 'debug-bytes');
            fs.writeFileSync(path.join(repo, 'app/build/build-info-debug.json'), JSON.stringify({
                versionName: V, commit: head.slice(0, 7), dirty: false, debuggable: true, apk: dbg, bytes: 11,
                sha256: crypto.createHash('sha256').update('debug-bytes').digest('hex'),
            }, null, 4));
        },
    });
    const r = s.publish(['--dry-run', '--dest', path.join(tmp(), 'public')]);
    assert.equal(r.status, 0, r.stderr);
    assert.match(r.stdout, new RegExp(`Note: debug APK\\(s\\) found in app/build \\(${dbg}\\) — not published\\.`));
    assert.match(r.stdout, new RegExp(`Dry run: checks and export passed.*${APK}`));
    assert.ok(!r.stdout.includes(`gh release create v${V} ${dbg}`));
});

test('F8: debug then release on same commit -> dry-run passes and names release APK', () => {
    const dbg = `zker-hub-link-${V}-1020300-debug.apk`;
    const s = setup({
        mutate: ({ repo, info, writeInfo, head }) => {
            fs.writeFileSync(path.join(repo, 'app/build', dbg), 'debug-bytes');
            fs.writeFileSync(path.join(repo, 'app/build/build-info-debug.json'), JSON.stringify({
                versionName: V, commit: head.slice(0, 7), dirty: false, debuggable: true, apk: dbg, bytes: 11,
                sha256: crypto.createHash('sha256').update('debug-bytes').digest('hex'),
            }, null, 4));
            writeInfo(info);
        },
    });
    const r = s.publish(['--dry-run', '--dest', path.join(tmp(), 'public')]);
    assert.equal(r.status, 0, r.stderr);
    assert.match(r.stdout, new RegExp(`Dry run: checks and export passed.*${APK}`));
});

refuses('F8: only a debug build exists -> refuses and says to build without --debug', {
    mutate: ({ repo, head }) => {
        fs.rmSync(path.join(repo, 'app/build/build-info.json'));
        const dbg = `zker-hub-link-${V}-1020300-debug.apk`;
        fs.writeFileSync(path.join(repo, 'app/build', dbg), 'debug-bytes');
        fs.writeFileSync(path.join(repo, 'app/build/build-info-debug.json'), JSON.stringify({
            versionName: V, commit: head.slice(0, 7), dirty: false, debuggable: true, apk: dbg, bytes: 11,
            sha256: crypto.createHash('sha256').update('debug-bytes').digest('hex'),
        }, null, 4));
    },
}, /without --debug/);

refuses('F8: stale release build plus HEAD debug build -> refuses on commit mismatch', {
    mutate: ({ repo, info, writeInfo, head }) => {
        writeInfo({ ...info, commit: 'abcdef0' });
        const dbg = `zker-hub-link-${V}-1020300-debug.apk`;
        fs.writeFileSync(path.join(repo, 'app/build', dbg), 'debug-bytes');
        fs.writeFileSync(path.join(repo, 'app/build/build-info-debug.json'), JSON.stringify({
            versionName: V, commit: head.slice(0, 7), dirty: false, debuggable: true, apk: dbg, bytes: 11,
            sha256: crypto.createHash('sha256').update('debug-bytes').digest('hex'),
        }, null, 4));
    },
}, /commit/);

refuses('release APK filename does not match the version being published', {
    mutate: ({ repo, info, writeInfo }) => {
        const wrong = 'zker-hub-link-0.9.9-90900.apk';
        fs.writeFileSync(path.join(repo, 'app/build', wrong), 'apk-bytes');
        writeInfo({ ...info, apk: wrong });
    },
}, /no release APK matching version/);

refuses('a -dirty.apk filename', {
    mutate: ({ repo, info, writeInfo }) => {
        const dirtyApk = `zker-hub-link-${V}-1020300-dirty.apk`;
        fs.writeFileSync(path.join(repo, 'app/build', dirtyApk), 'apk-bytes');
        writeInfo({ ...info, apk: dirtyApk });
    },
}, /dirty build/);

test('refuses: real APK whose embedded manifest versionName does not match the version being published', () => {
    const fakeAapt2 = path.join(tmp(), 'aapt2');
    fs.writeFileSync(fakeAapt2, "#!/usr/bin/env bash\necho \"package: name='com.zkerhub.link' versionCode='90900' versionName='0.9.9'\"\n", { mode: 0o755 });
    const s = setup({
        mutate: ({ repo, info, writeInfo }) => {
            const pkBytes = Buffer.from('PK\x03\x04fake-zip-apk');
            fs.writeFileSync(path.join(repo, 'app/build', APK), pkBytes);
            writeInfo({ ...info, bytes: pkBytes.length, sha256: crypto.createHash('sha256').update(pkBytes).digest('hex') });
        },
    });
    const r = run('bash', [path.join(s.repo, 'tools/release/publish.sh'), '--dry-run', '--dest', tmp()], {
        env: { ...process.env, AAPT2: fakeAapt2 },
    });
    assert.notEqual(r.status, 0);
    assert.match(r.stderr, /embeds versionName '0\.9\.9'/);
});

// ---- --test: GitHub pre-release from branch beta ----
const commit = (cwd, msg) => {
    git(cwd, ['add', '-A']);
    git(cwd, ['-c', 'user.name=t', '-c', 'user.email=t@example.test', 'commit', '-q', '-m', msg]);
};
// A dest as a previous stable export leaves it
function exported() {
    const dest = tmp();
    git(dest, ['init', '-q', '-b', 'main']);
    fs.writeFileSync(path.join(dest, '.zker-public-export'), '');
    fs.writeFileSync(path.join(dest, 'file'), 'stable\n');
    commit(dest, 'stable');
    return dest;
}
const branch = (dest) => git(dest, ['symbolic-ref', '--short', 'HEAD']);
const rev = (dest, ref) => git(dest, ['rev-parse', ref]);
const hasRef = (dest, ref) => run('git', ['show-ref', '--verify', '--quiet', ref], { cwd: dest }).status === 0;
const acted = (log) => log.filter((l) => /^(export|git)/.test(l) || l.startsWith('gh release create'));

test('--test: existing checks still run, including "release already exists"', () => {
    const s = setup({ releaseExists: true });
    const dest = exported();
    const r = s.publish(['--test', '--dest', dest], `${V}\n`);
    assert.notEqual(r.status, 0);
    assert.match(r.stderr, /already exists/);
    assert.deepEqual(acted(s.log()), []);
});

test('--test with --no-release stops', () => {
    const s = setup();
    const r = s.publish(['--test', '--no-release', '--dest', exported()], `${V}\n`);
    assert.notEqual(r.status, 0);
    assert.match(r.stderr, /--test.*--no-release/);
    assert.deepEqual(s.log(), []);
});

const testRefuses = (name, makeDest, pattern) => test(`--test refuses a dest ${name}`, () => {
    const s = setup();
    const dest = makeDest();
    const r = s.publish(['--test', '--dest', dest], `${V}\n`);
    assert.notEqual(r.status, 0);
    assert.match(r.stderr, pattern);
    assert.deepEqual(acted(s.log()), []);
});
testRefuses('that does not exist', () => path.join(tmp(), 'public'), /stable release comes first/);
testRefuses('without the export marker', () => {
    const d = exported();
    git(d, ['rm', '-q', '.zker-public-export']);
    commit(d, 'x');
    return d;
}, /stable release comes first/);
testRefuses('without a local main', () => {
    const d = exported();
    git(d, ['branch', '-m', 'other']);
    return d;
}, /stable release comes first/);
testRefuses('with uncommitted changes', () => {
    const d = exported();
    fs.writeFileSync(path.join(d, 'stray'), 'x');
    return d;
}, /uncommitted changes/);
testRefuses('on another branch', () => {
    const d = exported();
    git(d, ['switch', '-q', '-c', 'side']);
    return d;
}, /on branch 'side'/);

test('stable: a dest on another branch stops before the export', () => {
    const s = setup();
    const dest = exported();
    git(dest, ['switch', '-q', '-c', 'beta']);
    const r = s.publish(['--dest', dest], `${V}\n`);
    assert.notEqual(r.status, 0);
    assert.match(r.stderr, /on branch 'beta'/);
    assert.deepEqual(acted(s.log()), []);
});

test('--test: exports on beta, pushes beta, pre-releases the -test.apk copy; main unmoved; second run reuses beta', () => {
    const s = setup();
    const dest = exported();
    const main = rev(dest, 'main');
    const r = s.publish(['--test', '--dest', dest], `${V}\n`);
    assert.equal(r.status, 0, r.stderr);
    assert.match(r.stdout, /TEST pre-release/);
    assert.match(r.stdout, new RegExp(`zker-${V}-test\\.apk`));
    assert.match(r.stdout, /branch: +beta/);
    const log = s.log().filter((l) => !l.startsWith('gh auth') && !l.startsWith('gh release view'));
    assert.equal(log.length, 3, log.join('\n'));
    assert.match(log[0], /^export /);
    assert.equal(log[1], `git -C ${dest} push origin beta`);
    assert.match(log[2], new RegExp(`^gh release create v${V} \\S+/zker-${V}-test\\.apk --repo tcmean/zker-hub-link --title Zker Hub Link ${V} \\(test build\\) --notes-file \\S+ --target beta --prerelease --latest=false$`));
    assert.equal(fs.readFileSync(path.join(s.seen, `zker-${V}-test.apk`), 'utf8'), 'apk-bytes');
    assert.equal(fs.readFileSync(path.join(s.seen, 'notes'), 'utf8'),
        '**Test build, not for everyday use.** For normal use, get the latest stable release: ' +
        `https://github.com/tcmean/zker-hub-link/releases/latest\n\n## ${V}\nFixed\n- a thing\n\n`);
    assert.equal(fs.existsSync(path.dirname(log[2].split(' ')[4])), false, 'temp APK removed');
    assert.equal(branch(dest), 'main');
    assert.equal(rev(dest, 'main'), main);
    const beta = rev(dest, 'beta');
    assert.equal(rev(dest, 'beta~1'), main);
    const again = s.publish(['--test', '--dest', dest], `${V}\n`);
    assert.equal(again.status, 0, again.stderr);
    assert.equal(rev(dest, 'beta~1'), beta);
    assert.equal(rev(dest, 'main'), main);
    assert.equal(branch(dest), 'main');
});

test('--test: with no local beta it tracks origin/beta', () => {
    const s = setup();
    const dest = exported();
    git(dest, ['switch', '-q', '-c', 'tmpb']);
    fs.writeFileSync(path.join(dest, 'file'), 'earlier test\n');
    commit(dest, 'earlier');
    const earlier = rev(dest, 'HEAD');
    git(dest, ['switch', '-q', 'main']);
    git(dest, ['branch', '-q', '-D', 'tmpb']);
    git(dest, ['remote', 'add', 'origin', tmp()]);
    git(dest, ['update-ref', 'refs/remotes/origin/beta', earlier]);
    const r = s.publish(['--test', '--dest', dest], `${V}\n`);
    assert.equal(r.status, 0, r.stderr);
    assert.equal(rev(dest, 'beta~1'), earlier);
    assert.equal(git(dest, ['rev-parse', '--abbrev-ref', 'beta@{upstream}']), 'origin/beta');
    assert.equal(branch(dest), 'main');
});

for (const [name, extra] of [['export', { FAKE_EXPORT: 'fail' }], ['push', { FAKE_PUSH: '1' }], ['Ctrl+C', { FAKE_EXPORT: 'int' }]]) {
    test(`--test: a failed ${name} leaves dest on main and releases nothing`, () => {
        const s = setup();
        const dest = exported();
        const main = rev(dest, 'main');
        const r = s.publish(['--test', '--dest', dest], `${V}\n`, extra);
        assert.notEqual(r.status, 0);
        assert.equal(branch(dest), 'main');
        assert.equal(rev(dest, 'main'), main);
        assert.equal(s.log().filter((l) => l.startsWith('gh release create')).length, 0);
        // a half export is kept, and said so
        if (name !== 'push') {
            assert.equal(fs.existsSync(path.join(dest, 'exported')), true);
            assert.match(r.stderr, /uncommitted files/);
        }
    });
}

test('--test: when switching back fails, the half export is kept and the way back is printed', () => {
    const s = setup();
    const dest = exported();
    git(dest, ['switch', '-q', '-c', 'beta']);
    fs.writeFileSync(path.join(dest, 'file'), 'beta\n');
    commit(dest, 'beta');
    git(dest, ['switch', '-q', 'main']);
    const r = s.publish(['--test', '--dest', dest], `${V}\n`, { FAKE_EXPORT: 'fail', FAKE_EXPORT_FILE: 'file' });
    assert.notEqual(r.status, 0);
    assert.equal(branch(dest), 'beta');
    assert.notEqual(fs.readFileSync(path.join(dest, 'file'), 'utf8'), 'beta\n');
    assert.match(r.stderr, /stash push -u[\s\S]*switch main/);
});

test('--test: a wrong typed version leaves dest untouched', () => {
    const s = setup();
    const dest = exported();
    const r = s.publish(['--test', '--dest', dest], 'nope\n');
    assert.notEqual(r.status, 0);
    assert.equal(hasRef(dest, 'refs/heads/beta'), false);
    assert.deepEqual(acted(s.log()), []);
});

test('--dry-run --test changes nothing in dest and prints the push and pre-release', () => {
    const s = setup();
    const dest = exported();
    const before = git(dest, ['for-each-ref']);
    const r = s.publish(['--dry-run', '--test', '--dest', dest]);
    assert.equal(r.status, 0, r.stderr);
    assert.match(r.stdout, /Would run: git -C .* push origin beta/);
    assert.match(r.stdout, new RegExp(`Would run: gh release create v1\\.2\\.3 \\S*zker-${V}-test\\.apk .*--target beta --prerelease --latest=false`));
    assert.equal(git(dest, ['for-each-ref']), before);
    assert.equal(branch(dest), 'main');
    assert.equal(git(dest, ['status', '--porcelain']), '');
    assert.deepEqual(s.log().filter((l) => l.startsWith('git ') || l.startsWith('gh release create')), []);
});

// ---- R12: stable notes hold every section newer than the Latest release ----
const sections = '## 1.2.3\nnew\n\n## 1.2.2\nskipped test build\n\n## 1.2.1\nalready released\n\n## 1.2.0\nold\n';
const withSections = () => setup({
    mutate: ({ repo, info, writeInfo }) => {
        fs.writeFileSync(path.join(repo, 'app/res/raw/changelog.txt'), sections);
        git(repo, ['add', '-A']);
        git(repo, ['-c', 'user.name=t', '-c', 'user.email=t@example.test', 'commit', '-q', '-m', 'log']);
        writeInfo({ ...info, commit: git(repo, ['rev-parse', '--short=7', 'HEAD']) });
    },
});
const notesOf = (s) => fs.readFileSync(path.join(s.seen, 'notes'), 'utf8');

test('stable notes: every section newer than the Latest release, newest first', () => {
    const s = withSections();
    const r = s.publish(['--dest', path.join(tmp(), 'public')], `${V}\n`);
    assert.equal(r.status, 0, r.stderr);
    assert.equal(notesOf(s), '## 1.2.3\nnew\n\n## 1.2.2\nskipped test build\n\n');
    assert.ok(s.log().includes('gh release view --repo tcmean/zker-hub-link --json tagName --jq .tagName'));
});

test('stable notes: versions compare as numbers (1.2.10 is newer than 1.2.9)', () => {
    const version = '1.2.10';
    const s = setup({
        mutate: ({ repo, info, writeInfo }) => {
            fs.writeFileSync(path.join(repo, 'app/version.properties'), `versionName=${version}\n`);
            fs.writeFileSync(path.join(repo, 'app/res/raw/changelog.txt'),
                `## ${version}\nten\n\n## 1.2.9\nnine\n\n## 1.2.2\ntwo\n`);
            fs.writeFileSync(path.join(repo, 'app/build', `zker-${version}.apk`), 'apk-bytes');
            git(repo, ['add', '-A']);
            git(repo, ['-c', 'user.name=t', '-c', 'user.email=t@example.test', 'commit', '-q', '-m', 'ten']);
            writeInfo({ ...info, versionName: version, apk: `zker-${version}.apk`, commit: git(repo, ['rev-parse', '--short=7', 'HEAD']) });
        },
    });
    const r = s.publish(['--dest', path.join(tmp(), 'public')], `${version}\n`, { FAKE_LATEST: 'v1.2.9' });
    assert.equal(r.status, 0, r.stderr);
    assert.equal(notesOf(s), '## 1.2.10\nten\n\n');
});

test('--test notes: its own section only, the Latest release is not asked', () => {
    const s = withSections();
    const r = s.publish(['--test', '--dest', exported()], `${V}\n`, { FAKE_LATEST: '' });
    assert.equal(r.status, 0, r.stderr);
    assert.ok(notesOf(s).endsWith('releases/latest\n\n## 1.2.3\nnew\n\n'), notesOf(s));
    assert.ok(!s.log().some((l) => l.startsWith('gh release view --repo')));
});

for (const [name, latest, pattern] of [
    ['cannot be read', '', /Latest release .* cannot be read/],
    ['is this version', `v${V}`, /not older/],
    ['is newer', 'v1.3.0', /not older/],
    ['has an unknown tag', 'nightly', /cannot be read/],
]) {
    test(`stable notes: stops when the Latest release ${name}`, () => {
        const s = withSections();
        const r = s.publish(['--dest', tmp()], `${V}\n`, { FAKE_LATEST: latest });
        assert.notEqual(r.status, 0);
        assert.match(r.stderr, pattern);
        assert.deepEqual(acted(s.log()), []);
    });
}


// R63: two builds of one version; build-info.json names the newer one, and that one is published.
test('build 1 is published over build 0 of the same version', () => {
    const one = `zker-hub-link-${V}-1020301.apk`;
    const s = setup({
        mutate: ({ repo, info, writeInfo }) => {
            fs.writeFileSync(path.join(repo, 'app/build', one), 'apk-bytes-one');
            writeInfo({ ...info, apk: one, versionCode: 1020301, sha256: crypto.createHash('sha256').update('apk-bytes-one').digest('hex') });
        },
    });
    const r = s.publish(['--dry-run', '--dest', tmp()]);
    assert.equal(r.status, 0, r.stderr);
    assert.match(r.stdout, new RegExp(one.replaceAll('.', '\\.')));
    assert.ok(!r.stdout.includes(`zker-hub-link-${V}-1020300.apk`));
});
