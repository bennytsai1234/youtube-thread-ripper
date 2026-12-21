#!/bin/sh
# Build Thread Ripper patches, patch the original YouTube APK with official Morphe patches + ours,
# and install over the existing app (keeps app data; the vivo phone asks for confirmation on screen).
# Usage: install.sh [LOCAL_DIR]   (default: .local of this checkout; a worktree has none, so pass the
# main checkout's .local).
# Needs in LOCAL_DIR: youtube-21.35.448.apk, patches-2.6.0.mpp, Morphe.keystore,
# tools/morphe-desktop-2.8.0-all.jar. Needs JDK 21 (JDK21_HOME, default the Android Studio OpenJDK).
set -e
REPO=$(cd "$(dirname "$0")/../.." && pwd)
L=$(cd "${1:-$REPO/.local}" && pwd)
JDK=${JDK21_HOME:-"C:/Program Files (x86)/Android/openjdk/jdk-21.0.8"}
cd "$REPO"
# The corporate proxy's CA is only in the Windows certificate store; TLS verification stays on.
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) export JAVA_TOOL_OPTIONS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ;; esac
JAVA_HOME="$JDK" ./gradlew buildAndroid --no-daemon -q
VERSION=$(sed -n 's/^version *= *//p' gradle.properties)
MPP="$REPO/patches/build/libs/patches-$VERSION.mpp"
mkdir -p "$L/build"
OUT="$L/build/tr-$VERSION.apk"
rm -f "$OUT"
"$JDK/bin/java" -jar "$L/tools/morphe-desktop-2.8.0-all.jar" patch -p "$L/patches-2.6.0.mpp" -p "$MPP" \
  --keystore "$L/Morphe.keystore" --keystore-entry-alias Morphe --keystore-entry-password Morphe \
  -o "$OUT" -t "$L/build/tmp" "$L/youtube-21.35.448.apk" > "$L/build/tr-$VERSION.log" 2>&1 || true
grep -i -E "Applied:|SEVERE|fail|Saved" "$L/build/tr-$VERSION.log" || true
test -f "$OUT"
adb install -r "$OUT"
