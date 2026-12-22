#!/usr/bin/env bash
# Builds the Windows installer from Linux. Needs: mingw-w64, nsis, a Windows JDK 21 jmods folder (WINJMODS).
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="${VERSION:-1.0.0}"
WINJMODS="${WINJMODS:-$HOME/winjdk/pkg/Library/lib/jvm/jmods}"
STAGE=build/win/stage; OUT=build/win/out
rm -rf "$STAGE" "$OUT"; mkdir -p "$STAGE" "$OUT"
./gradlew -q windowsLibs
L=build/win/app/lib
zip -q -d $L/org.jetbrains.skiko.skiko-awt-runtime-all-*.jar 'libskiko-*' 'skiko-windows-arm64*' || true
zip -q -d $L/org.xerial.sqlite-jdbc-*.jar 'org/sqlite/native/Linux*' 'org/sqlite/native/Mac*' 'org/sqlite/native/FreeBSD*' 'org/sqlite/native/Windows/x86/*' 'org/sqlite/native/Windows/armv7/*' 'org/sqlite/native/Windows/aarch64/*' || true
python3 packaging/trim_icons.py src/main/kotlin $L/org.jetbrains.compose.material.material-icons-extended-desktop-*.jar
cp -r build/win/app "$STAGE/app"
jlink --module-path "$WINJMODS" \
  --add-modules java.base,java.desktop,java.sql,java.logging,java.naming,java.management,java.prefs,jdk.unsupported,jdk.crypto.ec,jdk.accessibility,jdk.localedata,jdk.charsets,jdk.zipfs,java.net.http \
  --include-locales=ar,en --strip-debug --no-header-files --no-man-pages --compress=zip-6 --output "$STAGE/runtime"
x86_64-w64-mingw32-windres packaging/launcher.rc -O coff -o build/win/launcher.res
x86_64-w64-mingw32-gcc -O2 -municode -mwindows packaging/launcher.c build/win/launcher.res -lshlwapi -o "$STAGE/Nazzemli.exe"
(cd packaging && makensis -V2 -DVERSION="$VERSION" -DSTAGE="$PWD/../$STAGE" -DOUTDIR="$PWD/../$OUT" installer.nsi)
ls -la "$OUT"
