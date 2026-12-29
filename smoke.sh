#!/bin/bash
# Installs the APK on an emulator, opens it and checks that it starts and that the framework names we hook exist.
set -euo pipefail
adb install DoubleTapPower.apk
adb shell am start -W -n dev.dtap.power/.MainActivity
sleep 3
adb shell uiautomator dump /sdcard/u.xml >/dev/null
adb shell cat /sdcard/u.xml | grep -o 'text="[^"]*"' | grep -v 'text=""'
adb shell cat /sdcard/u.xml | grep -q 'Double tap to turn ON'
if adb logcat -d | grep -A15 'FATAL EXCEPTION' | grep dev.dtap; then echo "crashed"; exit 1; fi
adb root >/dev/null; adb wait-for-device; sleep 2
echo "--- wake script report"
(echo MODE=report; cat app/assets/wake.sh) | adb shell sh
echo "--- hooked names in framework"
adb pull -q /system/framework/services.jar . && adb pull -q /system/framework/framework.jar .
mkdir -p s f && unzip -qo services.jar 'classes*.dex' -d s && unzip -qo framework.jar 'classes*.dex' -d f
for w in readConfigurationLocked mSupportsDoubleTapWakeConfig interceptKeyBeforeQueueing lockNow; do grep -qa $w s/*.dex && echo "$w ok"; done
for w in dispatchPointerEvent processPointerEvent goToSleep getPlayerState; do grep -qa $w f/*.dex && echo "$w ok"; done
