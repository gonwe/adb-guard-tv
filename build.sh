#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}
PLATFORM=${ANDROID_PLATFORM:-35}
TOOLS=${ANDROID_BUILD_TOOLS:-35.0.0}
BT="$SDK/build-tools/$TOOLS"
JAR="$SDK/platforms/android-$PLATFORM/android.jar"
for f in "$JAR" "$BT/aapt" "$BT/d8" "$BT/zipalign" "$BT/apksigner"; do
  if [[ ! -e "$f" ]]; then
    printf '缺少 Android SDK 文件：%s\n' "$f" >&2
    echo '安装 SDK 后执行：sdkmanager "platforms;android-35" "build-tools;35.0.0"' >&2
    echo '如果 SDK 不在 ~/Android/Sdk，请设置 ANDROID_HOME。' >&2
    exit 1
  fi
done
for c in javac jar keytool zip; do command -v "$c" >/dev/null || { echo "缺少 $c" >&2; exit 1; }; done
mkdir -p build dist
rm -rf build/classes build/dex
mkdir -p build/classes build/dex
find app/src/main/java -name '*.java' | sort > build/sources.txt
javac --release 8 -encoding UTF-8 -classpath "$JAR" -d build/classes @build/sources.txt
jar cf build/classes.jar -C build/classes .
"$BT/d8" --min-api 23 --lib "$JAR" --output build/dex build/classes.jar
"$BT/aapt" package -f -M app/src/main/AndroidManifest.xml -S app/src/main/res -I "$JAR" -F build/unsigned.apk
zip -q -j build/unsigned.apk build/dex/classes.dex
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
# Keep the same locally generated key for upgrades. Do not publish it.
KEY=${ADB_GUARD_KEYSTORE:-$PWD/.signing/guard.jks}
PASS=${ADB_GUARD_KEYPASS:-android}
mkdir -p "$(dirname "$KEY")"
if [[ ! -f "$KEY" ]]; then
  (umask 077; keytool -genkeypair -keystore "$KEY" -storetype JKS -storepass "$PASS" -keypass "$PASS" -alias adbguard -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=ADB Guard Local Build')
fi
"$BT/apksigner" sign --ks "$KEY" --ks-key-alias adbguard --ks-pass "pass:$PASS" --key-pass "pass:$PASS" --min-sdk-version 23 --v1-signing-enabled true --v2-signing-enabled true --out dist/adb-guard.apk build/aligned.apk
"$BT/apksigner" verify --min-sdk-version 23 --verbose dist/adb-guard.apk
"$BT/aapt" dump badging dist/adb-guard.apk | head -n 8 || true
printf '\nAPK: %s/dist/adb-guard.apk\n' "$PWD"
