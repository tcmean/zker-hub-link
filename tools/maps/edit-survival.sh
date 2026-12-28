#!/usr/bin/env bash
# Do saved speed-limit edits survive a map update? Simulates edits on the old limits.bin and checks them on the new one.
# Exit 1 when more than 2% are lost in a country. A pack is checked for its own country: add sg or my.
# Usage: bash tools/maps/edit-survival.sh <old limits.bin> <new limits.bin> [sg|my]
# Needs JDK 21 (JAVA_HOME) and the Android SDK, like app/build.sh.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
androidJar="${ANDROID_HOME:-$HOME/Android/Sdk}/platforms/android-37.0/android.jar"
if [ -z "${JAVA_HOME:-}" ] && [ -x /usr/lib/jvm/java-21-openjdk-amd64/bin/javac ]; then JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64; fi
JBIN="${JAVA_HOME:+$JAVA_HOME/bin/}"
[ -f "$androidJar" ] || { echo "Missing $androidJar (set ANDROID_HOME)" >&2; exit 2; }

classes="$(mktemp -d)"
trap 'rm -rf "$classes"' EXIT
"${JBIN}javac" -encoding UTF-8 -nowarn -implicit:class -classpath "$androidJar" -sourcepath "$root/app/src" -d "$classes" \
    "$root/app/test/com/zkerhub/link/app/EditSurvival.java" || exit 2
"${JBIN}java" -cp "$classes:$androidJar" com.zkerhub.link.app.EditSurvival "$@"
