#!/usr/bin/env bash
# Builds an installable, signed APK with the plain Android SDK command-line tools.
# No Gradle and no Android Studio: aapt2 -> javac -> d8 -> zipalign -> apksigner.
#
# You need
#   * a JDK, version 17 or newer (javac, java, keytool on PATH)
#   * an Android SDK with at least one platform and one build-tools folder;
#     point ANDROID_HOME (or ANDROID_SDK_ROOT) at it. The newest of each is used.
#
# Signing
#   Set KEYSTORE, KEYSTORE_PASS and KEY_ALIAS (and optionally KEY_PASS) to sign with
#   your own key. With none of them set, a throw-away debug key is generated inside
#   build/ so the script works out of the box. Debug-signed APKs install fine, but
#   each build has a different key, so Android will not update one over another.
#
# Works on Linux, macOS and Git Bash on Windows.
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
cd "$PROJ"                       # keep project paths relative: simple, and safe with spaces
OUT=build
APK_NAME="SalaryHikeCalculator.apk"

# ---- locate the SDK ---------------------------------------------------------------
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ]; then
    echo "error: set ANDROID_HOME to your Android SDK folder" >&2
    exit 1
fi

EXE=""
case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*) EXE=".exe" ;;
esac
if command -v cygpath >/dev/null 2>&1; then
    SDK="$(cygpath -u "$SDK")"
    native() { cygpath -m "$1"; }     # a Windows-style path, for java -jar / -cp
else
    native() { printf '%s' "$1"; }
fi

newest() { ls "$1" | grep -E "$2" | sort -V | tail -n 1; }

BT_NAME="$(newest "$SDK/build-tools" '^[0-9]')"
PF_NAME="$(newest "$SDK/platforms" '^android-[0-9]')"
if [ -z "$BT_NAME" ] || [ -z "$PF_NAME" ]; then
    echo "error: no build-tools or platform found under $SDK" >&2
    exit 1
fi
BT="$SDK/build-tools/$BT_NAME"
ANDROID_JAR="$SDK/platforms/$PF_NAME/android.jar"
AAPT="$BT/aapt$EXE"
AAPT2="$BT/aapt2$EXE"
ZIPALIGN="$BT/zipalign$EXE"
D8_JAR="$(native "$BT/lib/d8.jar")"
APKSIGNER_JAR="$(native "$BT/lib/apksigner.jar")"

# The manifest is the single source of truth for the minimum Android version.
MIN_SDK="$(sed -n 's/.*minSdkVersion="\([0-9]*\)".*/\1/p' AndroidManifest.xml | head -n 1)"

echo "SDK: $SDK  (build-tools $BT_NAME, $PF_NAME, minSdk $MIN_SDK)"

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "==> [1/7] aapt2 compile + link: resources and manifest"
"$AAPT2" compile --dir res -o "$OUT/res.zip"
"$AAPT2" link -o "$OUT/base.apk" -I "$ANDROID_JAR" --manifest AndroidManifest.xml \
    --java "$OUT/gen" "$OUT/res.zip"

echo "==> [2/7] javac: Java sources to class files (Java 8 bytecode)"
SOURCES=()
while IFS= read -r f; do SOURCES+=("$f"); done < <(find src "$OUT/gen" -name '*.java')
javac -encoding UTF-8 -Xlint:-options --release 8 -classpath "$ANDROID_JAR" -d "$OUT/classes" "${SOURCES[@]}"

echo "==> [3/7] d8: class files to Dalvik bytecode"
CLASSES=()
while IFS= read -r f; do CLASSES+=("$f"); done < <(find "$OUT/classes" -name '*.class')
java -cp "$D8_JAR" com.android.tools.r8.D8 --release --min-api "$MIN_SDK" \
    --lib "$ANDROID_JAR" --output "$OUT/dex" "${CLASSES[@]}"

echo "==> [4/7] packaging classes.dex into the APK"
cp "$OUT/base.apk" "$OUT/unaligned.apk"
( cd "$OUT/dex" && "$AAPT" add ../unaligned.apk classes.dex >/dev/null )

echo "==> [5/7] zipalign"
"$ZIPALIGN" -f -p 4 "$OUT/unaligned.apk" "$OUT/aligned.apk"

echo "==> [6/7] signing"
if [ -n "${KEYSTORE:-}" ]; then
    : "${KEYSTORE_PASS:?KEYSTORE_PASS must be set together with KEYSTORE}"
    : "${KEY_ALIAS:?KEY_ALIAS must be set together with KEYSTORE}"
    export KEYSTORE_PASS KEY_PASS="${KEY_PASS:-$KEYSTORE_PASS}"
    KS="$KEYSTORE"
    ALIAS="$KEY_ALIAS"
    echo "    using the key from \$KEYSTORE"
else
    export KEYSTORE_PASS="android" KEY_PASS="android"
    KS="$OUT/debug.jks"
    ALIAS="debug"
    echo "    no KEYSTORE set: generating a throw-away debug key"
    keytool -genkeypair -keystore "$KS" -alias "$ALIAS" -keyalg RSA -keysize 2048 \
        -validity 10000 -storepass "$KEYSTORE_PASS" -keypass "$KEY_PASS" \
        -dname "CN=Salary Hike Calculator (debug build)" >/dev/null 2>&1
fi
# Passwords go in through the environment, so they never show in a process list.
java -jar "$APKSIGNER_JAR" sign \
    --ks "$KS" --ks-key-alias "$ALIAS" \
    --ks-pass env:KEYSTORE_PASS --key-pass env:KEY_PASS \
    --min-sdk-version "$MIN_SDK" \
    --out "$OUT/$APK_NAME" "$OUT/aligned.apk"

echo "==> [7/7] verify"
java -jar "$APKSIGNER_JAR" verify --min-sdk-version "$MIN_SDK" --verbose "$OUT/$APK_NAME"
echo
"$AAPT" dump badging "$OUT/$APK_NAME" | head -n 4
echo
ls -l "$OUT/$APK_NAME"
