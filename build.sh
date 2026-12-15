#!/usr/bin/env bash
# No-Gradle build: aapt2 -> javac -> d8 -> zipalign -> apksigner.
# Works on Linux and in Termux (pkg install openjdk-17 aapt2 d8 apksigner zipalign).
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
BT="${BUILD_TOOLS:-$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)}"
JAR="${ANDROID_JAR:-$(ls -d "$SDK"/platforms/android-* | grep -E 'android-[0-9]+$' | sort -V | tail -1)/android.jar}"
VN="${VERSION_NAME:-1.0.0}"
VC="${VERSION_CODE:-1}"

rm -rf build out
mkdir -p build/gen build/classes out

echo "== resources"
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml \
  --java build/gen --min-sdk-version 24 --target-sdk-version 33 \
  --version-code "$VC" --version-name "$VN" build/res.zip

echo "== compile"
javac -source 8 -target 8 -Xlint:-options -bootclasspath "$JAR" -d build/classes \
  $(find src build/gen -name '*.java')

echo "== dex"
"$BT/d8" --release --min-api 24 --lib "$JAR" --output build \
  $(find build/classes -name '*.class')

echo "== package"
cp build/base.apk build/unsigned.apk
(cd build && zip -q -j unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

echo "== sign"
KS="${KEYSTORE:-}"
if [ -z "$KS" ]; then
  KS=build/debug.jks
  keytool -genkeypair -keystore "$KS" -storepass android -keypass android \
    -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=StorageMaid Debug" >/dev/null 2>&1
  KS_PASS=android; KEY_ALIAS=debug
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:${KS_PASS}" --ks-key-alias "${KEY_ALIAS}" \
  --out out/StorageMaid-"$VN".apk build/aligned.apk

echo "Built: out/StorageMaid-$VN.apk"
