#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TOOLING="$ROOT/.tooling"
SDK="$TOOLING/android-sdk"
BUILD_TOOLS="$SDK/build-tools/35.0.0"
KEYSTORE_DIR="$TOOLING/keystore"
KEYSTORE="$KEYSTORE_DIR/yinji-release.jks"
KEY_PASS_FILE="$KEYSTORE_DIR/keystore.pass"
OUT_DIR="$ROOT/release-output"

export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME="$SDK"
export ANDROID_SDK_ROOT="$SDK"
export ANDROID_USER_HOME="$TOOLING/android-home"
export GRADLE_USER_HOME="$TOOLING/gradle-home"

mkdir -p "$ANDROID_USER_HOME" "$GRADLE_USER_HOME" "$KEYSTORE_DIR" "$OUT_DIR"

if [ ! -f "$KEYSTORE" ]; then
  PASS="$(python3 -c 'import secrets; print(secrets.token_urlsafe(24))')"
  printf '%s' "$PASS" > "$KEY_PASS_FILE"
  chmod 600 "$KEY_PASS_FILE"
  "$JAVA_HOME/bin/keytool" -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storetype PKCS12 \
    -keyalg RSA \
    -keysize 4096 \
    -validity 10000 \
    -alias yinji-release \
    -storepass "$PASS" \
    -keypass "$PASS" \
    -dname "CN=Yinji Local Build, OU=Personal, O=Yinji, L=Local, ST=Local, C=CN"
  chmod 600 "$KEYSTORE"
fi

PASS="$(cat "$KEY_PASS_FILE")"

cd "$ROOT"
./gradlew --no-daemon :app:assembleRelease

VERSION_NAME="$(grep -E 'versionName\s*=' "$ROOT/app/build.gradle.kts" | head -n 1 | sed -E 's/.*"([^"]+)".*/\1/')"
UNSIGNED="$ROOT/app/build/outputs/apk/release/app-release-unsigned.apk"
ALIGNED="$OUT_DIR/yinji-aligned.apk"
SIGNED="$OUT_DIR/yinji-v${VERSION_NAME}-signed.apk"

rm -f "$ALIGNED" "$SIGNED" "$SIGNED.idsig"
"$BUILD_TOOLS/zipalign" -p -f 4 "$UNSIGNED" "$ALIGNED"
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias yinji-release \
  --ks-pass "pass:$PASS" \
  --key-pass "pass:$PASS" \
  --out "$SIGNED" \
  "$ALIGNED"
rm -f "$ALIGNED" "$SIGNED.idsig"

"$BUILD_TOOLS/apksigner" verify --verbose --print-certs "$SIGNED"
shasum -a 256 "$SIGNED" | tee "$OUT_DIR/SHA256SUMS.txt"
ls -lh "$SIGNED"
