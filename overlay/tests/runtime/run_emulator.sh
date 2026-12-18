#!/usr/bin/env bash
set -euo pipefail
apk="$(find artifact -maxdepth 1 -name '*.apk' -type f)"
test -s "$apk"
test -s test-bin/test-signed.apk
target=tr.levo.fermata
[[ "$VARIANT" != auto ]] || target+=.auto
collect() {
  adb logcat -d -v threadtime > diagnostics/emulator-logcat.log 2>&1 || true
  adb shell dumpsys activity activities > diagnostics/emulator-activities.log 2>&1 || true
  adb shell uiautomator dump /sdcard/levo-window.xml >/dev/null 2>&1 && adb pull /sdcard/levo-window.xml diagnostics/emulator-window.xml >/dev/null 2>&1 || true
}
trap collect EXIT
adb wait-for-device
[[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]
adb shell getprop > diagnostics/emulator-properties.log
adb shell input keyevent 82
# Disable system error dialogs only on the disposable CI emulator.
adb shell settings put global hide_error_dialogs 1
adb shell settings put global show_first_crash_dialog 0
adb shell settings put secure anr_show_background 0
adb shell am force-stop com.google.android.apps.nexuslauncher || true
adb shell am force-stop com.android.launcher3 || true
adb logcat -c
# Fresh CI emulator only: disable any preinstalled official external apps so
# fallback behavior is tested deterministically. Never applied to user devices.
for p in com.google.android.youtube com.yandex.yandexmaps; do
    if adb shell pm list packages "$p" | tr -d '\r' | grep -qx "package:$p"; then
        adb shell pm disable-user --user 0 "$p"
    fi
done
sha256sum -c artifact/SHA256SUMS.txt
# Compare actual signing certificate, not the signing mode label.
diff <(grep -F "certificate SHA-256 digest:" diagnostics/apk-signature.log) <(grep -F "certificate SHA-256 digest:" diagnostics/harness-signature.log)
adb install -r -g "$apk" | tee diagnostics/emulator-install.log
adb install -r -g test-bin/test-signed.apk | tee diagnostics/harness-install.log
grep -qx Success diagnostics/emulator-install.log
grep -qx Success diagnostics/harness-install.log
adb shell pm path "$target" > diagnostics/emulator-installed-package.log
passed=0
for attempt in 1 2; do
  adb shell am force-stop "$target"
  adb shell am force-stop tr.levo.fermata.testharness
  adb shell pm clear "$target" | tee "diagnostics/reset-$attempt.log"
  adb shell input keyevent 82
  if timeout 1350s adb shell am instrument -w -r tr.levo.fermata.testharness/.Smoke | tee "diagnostics/runtime-$attempt.log"; then
    if python3 overlay/tests/runtime/check_runtime_log.py "diagnostics/runtime-$attempt.log" > "diagnostics/verdict-$attempt.log" 2>&1; then
      passed=1
    fi
  fi
  cp "diagnostics/runtime-$attempt.log" diagnostics/runtime.log
  adb logcat -d -v threadtime > "diagnostics/logcat-$attempt.log" || true
  adb shell dumpsys activity activities > "diagnostics/activities-$attempt.log" || true
  if [[ "$passed" == 1 ]]; then break; fi
  sleep 10
done
python3 overlay/tests/runtime/check_runtime_log.py diagnostics/runtime.log | tee diagnostics/runtime-verdict.log
[[ "$passed" == 1 ]]
sha256sum -c artifact/SHA256SUMS.txt
cp diagnostics/runtime.log diagnostics/runtime-verdict.log artifact/
