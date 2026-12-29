#!/bin/bash
# Builds build/DoubleTapPower.apk with the Android SDK tools; signed when KEYSTORE and KS_PASS are set.
set -euo pipefail
BT=$(ls -d "$ANDROID_HOME"/build-tools/[0-9]* | grep -v rc | sort -V | tail -1)
JAR=$(ls "$ANDROID_HOME"/platforms/android-3[3-9]*/android.jar | sort -V | tail -1)
echo "Using $BT and $JAR"
rm -rf build; mkdir -p build/stubs build/classes build/test build/dex
javac -nowarn -d build/stubs $(find stubs -name '*.java')
javac -Xlint:-options -source 11 -target 11 -cp "$JAR:build/stubs" -d build/classes $(find app/java -name '*.java')
javac -cp build/classes -d build/test test/TapTest.java
java -cp build/classes:build/test TapTest
sh -n app/assets/wake.sh
"$BT/d8" --release --min-api 28 --lib "$JAR" --classpath build/stubs --output build/dex $(find build/classes -name '*.class')
"$BT/aapt2" compile --dir app/res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest app/AndroidManifest.xml -A app/assets --min-sdk-version 28 --target-sdk-version 34 \
  --version-code "${VERSION_CODE:-1}" --version-name "1.0.${VERSION_CODE:-1}" -o build/raw.apk build/res.zip
(cd build/dex && zip -q ../raw.apk classes.dex)
"$BT/zipalign" -f 4 build/raw.apk build/aligned.apk
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-type PKCS12 --ks-pass env:KS_PASS --out build/DoubleTapPower.apk build/aligned.apk
"$BT/apksigner" verify --verbose build/DoubleTapPower.apk | head -5
"$BT/aapt2" dump badging build/DoubleTapPower.apk | grep -E '^package|sdkVersion|targetSdk'
unzip -l build/DoubleTapPower.apk
