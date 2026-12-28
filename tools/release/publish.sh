#!/usr/bin/env bash
# The owner's one-command publish: checks the build, exports the public copy, pushes it, creates the GitHub Release of the
# current version with its APK. OWNER ONLY (DECISIONS GR32, GR34): agents never run it for real; use --dry-run to rehearse.
# --test publishes a GitHub pre-release instead: source on branch beta, main untouched (DECISIONS GR41).
# Usage: bash tools/release/publish.sh [--dest <folder>] [--no-release] [--test] [--dry-run]
set -euo pipefail

usage() { echo 'Usage: publish.sh [--dest <folder>] [--no-release] [--test] [--dry-run]' >&2; exit 2; }
fail() { echo "Stopped: $1" >&2; exit 1; }

dest="$HOME/Dev/projects/zker-hub-link-public"
noRelease=0
dryRun=0
testBuild=0
while [ $# -gt 0 ]; do
    case "$1" in
        --dest) [ $# -ge 2 ] || usage; dest="$2"; shift 2 ;;
        --no-release) noRelease=1; shift ;;
        --dry-run) dryRun=1; shift ;;
        --test) testBuild=1; shift ;;
        *) usage ;;
    esac
done
[ "$testBuild" -eq 0 ] || [ "$noRelease" -eq 0 ] || fail "--test cannot be used with --no-release: a test build is only published as a pre-release."

name='tcmean'
email='5118651+tcmean@users.noreply.github.com'
ghRepo='tcmean/zker-hub-link'
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(git -C "$here" rev-parse --show-toplevel)"

# ---- checks ----
[ -z "$(git -C "$repo" status --porcelain)" ] || fail "the work tree is dirty. Commit or discard changes first."
version="$(sed -n 's/^versionName=//p' "$repo/app/version.properties" | tr -d '\r')"
[ -n "$version" ] || fail "no versionName in app/version.properties."
info="$repo/app/build/build-info.json"
if [ ! -f "$info" ]; then
    if [ -f "$repo/app/build/build-info-debug.json" ]; then
        fail "$info is missing (only a debug build was found). Run bash app/build.sh without --debug first."
    fi
    fail "$info is missing. Run bash app/build.sh first."
fi
jstr() { sed -n "s/.*\"$1\": *\"\([^\"]*\)\".*/\1/p" "$info" | head -n 1; }
infoVersion="$(jstr versionName)"
infoCommit="$(jstr commit)"
infoApk="$(jstr apk)"
infoSha="$(jstr sha256)"
infoDirty="$(sed -n 's/.*"dirty": *\([a-z]*\).*/\1/p' "$info" | head -n 1)"
infoDebuggable="$(sed -n 's/.*"debuggable": *\([a-z]*\).*/\1/p' "$info" | head -n 1)"
head="$(git -C "$repo" rev-parse HEAD)"
[ "$infoVersion" = "$version" ] || fail "the build is version '$infoVersion', not $version. Rebuild."
[ -n "$infoCommit" ] && [ "${head#"$infoCommit"}" != "$head" ] || fail "the build is of commit '$infoCommit', not HEAD ${head:0:7}. Rebuild."
[ "$infoDirty" = "false" ] || fail "the build was made from a dirty tree. Rebuild on a clean commit."
[ "$infoDebuggable" = "false" ] || fail "the build is debuggable (or missing debuggable=false in build-info.json). Rebuild without --debug."
apk="$repo/app/build/$infoApk"
[ -n "$infoApk" ] && [ -f "$apk" ] || fail "no release APK for version $version: '$infoApk' is not in app/build. Run bash app/build.sh without --debug first."
[ "${infoApk%-debug.apk}" = "$infoApk" ] || fail "the APK '$infoApk' is a debug build. Rebuild without --debug."
[ "${infoApk#*-dirty}" = "$infoApk" ] || fail "the APK '$infoApk' is a dirty build. Rebuild on a clean commit."
case "$infoApk" in
    *"-${version}.apk"|*"-${version}-"*.apk) ;;
    *) fail "no release APK matching version $version found ('$infoApk'). Run bash app/build.sh without --debug." ;;
esac
[ "$(sha256sum "$apk" | cut -d' ' -f1)" = "$infoSha" ] || fail "the APK's sha256 does not match build-info.json. Rebuild."
if [ -f "$repo/app/AndroidManifest.xml" ] && grep -q 'android:debuggable="true"' "$repo/app/AndroidManifest.xml"; then
    fail "app/AndroidManifest.xml has android:debuggable=\"true\" enabled."
fi
aapt2Bin="${AAPT2:-}"
if [ -z "$aapt2Bin" ] && [ -x "${ANDROID_HOME:-$HOME/Android/Sdk}/build-tools/36.0.0/aapt2" ]; then
    aapt2Bin="${ANDROID_HOME:-$HOME/Android/Sdk}/build-tools/36.0.0/aapt2"
fi
if [ -n "$aapt2Bin" ] && [ -x "$aapt2Bin" ] && head -c 2 "$apk" 2>/dev/null | grep -q '^PK'; then
    badging="$("$aapt2Bin" dump badging "$apk" 2>/dev/null || true)"
    if printf '%s\n' "$badging" | grep -q '^application-debuggable$'; then
        fail "the APK has android:debuggable enabled. Rebuild without --debug."
    fi
    apkVer="$(printf '%s\n' "$badging" | sed -nE "s/^package:.*versionName='([^']*)'.*/\1/p" | head -n 1)"
    if [ -n "$apkVer" ] && [ "$apkVer" != "$version" ]; then
        fail "no release APK matching version $version: '$infoApk' embeds versionName '$apkVer'. Rebuild without --debug."
    fi
fi

notes="$(mktemp)"
tmpDest=''
tmpApk=''
onBeta=0
# $dest goes back to main however the run ends. Never forced: what a failed export left behind is kept.
backToMain() {
    if ! git -C "$dest" switch -q main; then
        echo "Could not switch $dest back to main. Keep its uncommitted files aside, then switch:" >&2
        echo "  git -C \"$dest\" stash push -u" >&2
        echo "  git -C \"$dest\" switch main" >&2
    elif [ -n "$(git -C "$dest" status --porcelain)" ]; then
        echo "Note: $dest is back on main with uncommitted files from the unfinished export. Check: git -C \"$dest\" status" >&2
    fi
}
cleanup() {
    trap '' INT TERM HUP
    [ "$onBeta" -eq 0 ] || backToMain
    rm -f "$notes"
    [ -z "$tmpDest" ] || rm -rf "$tmpDest"
    [ -z "$tmpApk" ] || rm -rf "$tmpApk"
}
trap cleanup EXIT
trap 'exit 129' HUP
trap 'exit 130' INT
trap 'exit 143' TERM
awk -v h="## $version" '$0 == h { on = 1; print; next } /^## / { on = 0 } on' "$repo/app/res/raw/changelog.txt" > "$notes"
[ -s "$notes" ] || fail "app/res/raw/changelog.txt has no '## $version' section."

command -v gh >/dev/null 2>&1 || fail "gh is not installed."
gh auth status >/dev/null 2>&1 || fail "gh is not logged in (gh auth login)."
if [ "$noRelease" -eq 0 ] && gh release view "v$version" --repo "$ghRepo" >/dev/null 2>&1; then
    fail "the release v$version already exists on $ghRepo."
fi

# A stable release's notes hold every changelog section newer than the current Latest release, newest first (R12):
# whoever updates from it has not seen those of the test builds in between
if [ "$testBuild" -eq 0 ] && [ "$noRelease" -eq 0 ]; then
    latest="$(gh release view --repo "$ghRepo" --json tagName --jq .tagName)" || latest=''
    latest="${latest#v}"
    [[ "$latest" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "the Latest release of $ghRepo cannot be read, so the notes cannot be made."
    [ "$latest" != "$version" ] && [ "$(printf '%s\n%s\n' "$latest" "$version" | sort -V | head -n 1)" = "$latest" ] \
        || fail "the Latest release, $latest, is not older than $version."
    awk -v from="$latest" -v to="$version" '
        function n(v, p) { split(v, p, "."); return p[1] * 1000000000000 + p[2] * 1000000 + p[3] }
        /^## / { on = $2 ~ /^[0-9]+\.[0-9]+\.[0-9]+$/ && n($2) > n(from) && n($2) <= n(to) }
        on' "$repo/app/res/raw/changelog.txt" > "$notes"
fi

# ---- the dest must be on main; --test also needs a previous export to branch from ----
destBranch=''
[ ! -e "$dest/.git" ] || destBranch="$(git -C "$dest" symbolic-ref -q --short HEAD || echo '(detached HEAD)')"
if [ "$testBuild" -eq 1 ]; then
    { [ -f "$dest/.zker-public-export" ] && [ -e "$dest/.git" ] && git -C "$dest" show-ref -q --verify refs/heads/main; } \
        || fail "$dest is not a previous export with a main branch. A stable release comes first (run without --test)."
fi
[ -z "$destBranch" ] || [ "$destBranch" = main ] || fail "$dest is on branch '$destBranch', not main. Run: git -C \"$dest\" switch main"
if [ "$testBuild" -eq 1 ]; then
    [ -z "$(git -C "$dest" status --porcelain)" ] || fail "$dest has uncommitted changes, perhaps from an unfinished run. Discard them first (do not commit them to main)."
fi

size="$(stat -c %s "$apk")"
debugApks=()
while IFS= read -r d; do [ -n "$d" ] && debugApks+=("$(basename "$d")"); done < <(find "$repo/app/build" -maxdepth 1 -type f -name "zker-*${version}*-debug.apk" 2>/dev/null | sort)
if [ "${#debugApks[@]}" -gt 0 ]; then
    echo "Note: debug APK(s) found in app/build (${debugApks[*]}) — not published."
fi
message="Zker Hub Link $version"
branch=main
pushCmd="git -C $dest push origin main"
relCmd="gh release create v$version $apk --repo $ghRepo --title \"$message\" --notes-file <changelog since the Latest release, up to $version> --target main"
if [ "$testBuild" -eq 1 ]; then
    branch=beta
    testName="${infoApk%.apk}-test.apk"
    title="$message (test build)"
    pushCmd="git -C $dest push origin beta"
    relCmd="gh release create v$version <temp>/$testName --repo $ghRepo --title \"$title\" --notes-file <test note + changelog $version> --target beta --prerelease --latest=false"
fi

# ---- dry run: export to a temporary folder, print what would run ----
if [ "$dryRun" -eq 1 ]; then
    tmpDest="$(mktemp -d)"
    bash "$here/export-public.sh" "$tmpDest" --name "$name" --email "$email" --message "$message"
    echo "Dry run: checks and export passed (version $version, commit ${head:0:7}, $infoApk, $size bytes)."
    echo "Would run: $pushCmd"
    if [ "$noRelease" -eq 0 ]; then echo "Would run: $relCmd"; fi
    exit 0
fi

# ---- confirm ----
echo "About to publish:"
echo "  version: $version"
echo "  commit:  ${head:0:7}"
echo "  APK:     $infoApk ($size bytes)"
echo "  dest:    $dest"
if [ "$testBuild" -eq 1 ]; then
    echo "  release: TEST pre-release v$version on $ghRepo"
    echo "  upload:  $testName"
    echo "  branch:  beta"
elif [ "$noRelease" -eq 1 ]; then echo "  release: none (--no-release)"; else echo "  release: v$version on $ghRepo"; fi
printf 'Type the version (%s) to continue: ' "$version"
answer=''
read -r answer || true
[ "$answer" = "$version" ] || fail "'$answer' is not $version. Nothing was exported or pushed."

# ---- publish ----
if [ "$testBuild" -eq 1 ]; then
    tmpApk="$(mktemp -d)"
    cp "$apk" "$tmpApk/$testName"
    [ "$(sha256sum "$tmpApk/$testName" | cut -d' ' -f1)" = "$infoSha" ] || fail "the copy of the APK does not match its sha256. Nothing was exported or pushed."
    onBeta=1
    if git -C "$dest" show-ref -q --verify refs/heads/beta; then
        git -C "$dest" switch -q beta
    elif git -C "$dest" show-ref -q --verify refs/remotes/origin/beta; then
        git -C "$dest" switch -q -c beta --track origin/beta
    else
        git -C "$dest" switch -q -c beta main
    fi
fi
bash "$here/export-public.sh" "$dest" --name "$name" --email "$email" --message "$message"
git -C "$dest" push origin "$branch"
if [ "$testBuild" -eq 1 ]; then
    testNotes="$tmpApk/notes"
    {
        printf '**Test build, not for everyday use.** For normal use, get the latest stable release: https://github.com/%s/releases/latest\n\n' "$ghRepo"
        cat "$notes"
    } > "$testNotes"
    gh release create "v$version" "$tmpApk/$testName" --repo "$ghRepo" --title "$title" --notes-file "$testNotes" --target beta --prerelease --latest=false
    echo "Published test build $version (pre-release)."
    exit 0
fi
if [ "$noRelease" -eq 0 ]; then
    gh release create "v$version" "$apk" --repo "$ghRepo" --title "$message" --notes-file "$notes" --target main
fi
echo "Published $version."
