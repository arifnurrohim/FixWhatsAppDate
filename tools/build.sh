#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/data/data/com.termux/files/home/.suroot/android-sdk}}"

if [ -n "${ANDROID_PLATFORM:-}" ] && [ -f "$ANDROID_PLATFORM/android.jar" ]; then
    PLATFORM_DIR="$ANDROID_PLATFORM"
else
    PLATFORM_DIR=""
    for candidate in \
        "$SDK/platforms/android-37" \
        "$SDK/platforms/android-36" \
        "$SDK/platforms/android-35" \
        "$SDK/platforms/android-34"; do
        if [ -f "$candidate/android.jar" ]; then
            PLATFORM_DIR="$candidate"
            break
        fi
    done
fi

if [ -z "$PLATFORM_DIR" ] || [ ! -f "$PLATFORM_DIR/android.jar" ]; then
    echo "Android platform not found under $SDK/platforms" >&2
    exit 1
fi
ANDROID_JAR="$PLATFORM_DIR/android.jar"

BT_VERSION="${BUILD_TOOLS_VERSION:-}"
if [ -z "$BT_VERSION" ]; then
    BT_VERSION="$(ls "$SDK/build-tools" | sort -V | tail -n1)"
fi
BT="$SDK/build-tools/$BT_VERSION"
if [ ! -x "$BT/aapt2" ]; then
    echo "Build tools not found at $BT" >&2
    exit 1
fi

VERSION_NAME="$(sed -n 's/^VERSION_NAME=//p' version.properties | head -n1)"
VERSION_CODE="$(sed -n 's/^VERSION_CODE=//p' version.properties | head -n1)"
VERSION_NAME="${VERSION_NAME:-1.0.0}"
VERSION_CODE="${VERSION_CODE:-1}"

if [ -f "$ROOT/env_fixwhatsapp" ]; then
    set -a
    . "$ROOT/env_fixwhatsapp"
    set +a
fi

rm -rf "$ROOT/build"
mkdir -p "$ROOT/build/res" "$ROOT/build/gen" "$ROOT/build/classes" "$ROOT/build/dex"

echo "Compiling resources..."
"$BT/aapt2" compile --dir app/src/main/res -o build/res/compiled.zip

echo "Linking resources..."
"$BT/aapt2" link \
    -o build/app-unsigned.apk \
    -I "$ANDROID_JAR" \
    --manifest app/src/main/AndroidManifest.xml \
    -R build/res/compiled.zip \
    --java build/gen \
    --auto-add-overlay \
    --min-sdk-version 26 \
    --target-sdk-version 34 \
    --version-code "$VERSION_CODE" \
    --version-name "$VERSION_NAME"

echo "Compiling Java..."
find app/src/main/java build/gen -name '*.java' > build/sources.txt
javac -source 8 -target 8 -Xlint:-options \
    -classpath "$ANDROID_JAR" \
    -d build/classes \
    @build/sources.txt

echo "Dexing..."
mapfile -t CLASS_FILES < <(find build/classes -name '*.class')
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex \
    "${CLASS_FILES[@]}"

( cd build/dex && zip -q ../app-unsigned.apk classes.dex )

echo "Aligning..."
"$BT/zipalign" -f 4 build/app-unsigned.apk build/app-aligned.apk

if [ -n "${KEYSTORE:-}" ] && [ -f "$ROOT/$KEYSTORE" ] \
        && [ -n "${STORE_PASS:-}" ] && [ -n "${KEY_ALIAS:-}" ]; then
    echo "Signing with $KEYSTORE..."
    KEY_PASS="${KEY_PASS:-$STORE_PASS}"
    "$BT/apksigner" sign \
        --ks "$ROOT/$KEYSTORE" \
        --ks-pass "pass:$STORE_PASS" \
        --key-pass "pass:$KEY_PASS" \
        --ks-key-alias "$KEY_ALIAS" \
        --out "build/FixWhatsApp-$VERSION_NAME.apk" \
        build/app-aligned.apk
else
    echo "Signing with generated debug key..."
    DEBUG_KS="$ROOT/build/debug.keystore"
    if [ ! -f "$DEBUG_KS" ]; then
        keytool -genkeypair \
            -keystore "$DEBUG_KS" \
            -alias androiddebugkey \
            -storepass android \
            -keypass android \
            -keyalg RSA \
            -keysize 2048 \
            -validity 10000 \
            -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
    fi
    "$BT/apksigner" sign \
        --ks "$DEBUG_KS" \
        --ks-pass "pass:android" \
        --key-pass "pass:android" \
        --ks-key-alias androiddebugkey \
        --out "build/FixWhatsApp-$VERSION_NAME.apk" \
        build/app-aligned.apk
fi

cp "build/FixWhatsApp-$VERSION_NAME.apk" "$ROOT/FixWhatsApp-$VERSION_NAME.apk"
"$BT/apksigner" verify --print-certs "build/FixWhatsApp-$VERSION_NAME.apk"
echo "Built build/FixWhatsApp-$VERSION_NAME.apk"
