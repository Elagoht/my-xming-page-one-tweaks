#!/bin/bash
# Builds and signs one app without Gradle. Usage: ./build.sh <folder in apps/>
# Output: build/<app>.apk. Needs ANDROID_HOME and JDK 17.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"; APP="${1:?Usage: build.sh <app>}"; SRC="$ROOT/apps/$APP"; OUT="$ROOT/build/$APP"
[ -f "$SRC/AndroidManifest.xml" ] || { echo "No such app: $APP" >&2; exit 1; }
SDK="${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK}"; BT="$SDK/build-tools/34.0.0"; JAR="$SDK/platforms/android-30/android.jar"
[ -z "${JAVA_HOME:-}" ] || export PATH="$JAVA_HOME/bin:$PATH"
KEYS="${SIGNING_DIR:-$ROOT/signing}"
if [ ! -f "$KEYS/key.jks" ]; then
  # A release signed with a throwaway key could never be updated.
  [ -z "${REQUIRE_KEY:-}" ] || { echo "Signing key missing" >&2; exit 1; }
  mkdir -p "$KEYS"; chmod 700 "$KEYS"; (umask 077; openssl rand -hex 16 >"$KEYS/pass")
  keytool -genkeypair -keystore "$KEYS/key.jks" -storepass:file "$KEYS/pass" -alias app -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Xming Tweaks"
fi
rm -rf "$OUT" "$ROOT/build/$APP.apk"; mkdir -p "$OUT/classes" "$OUT/gen"
"$BT/aapt2" compile --dir "$SRC/res" -o "$OUT/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest "$SRC/AndroidManifest.xml" --java "$OUT/gen" -o "$OUT/unsigned.apk" "$OUT/res.zip"
find "$SRC/src" "$OUT/gen" -name '*.java' >"$OUT/sources"
javac -Xlint:all,-options,-deprecation -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d "$OUT/classes" @"$OUT/sources"
(cd "$OUT/classes" && jar cf ../classes.jar .)
"$BT/d8" --release --min-api 30 --lib "$JAR" --output "$OUT" "$OUT/classes.jar"
(cd "$OUT" && zip -qj unsigned.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "$KEYS/key.jks" --ks-pass "file:$KEYS/pass" --out "$ROOT/build/$APP.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify "$ROOT/build/$APP.apk"; ls -l "$ROOT/build/$APP.apk"
