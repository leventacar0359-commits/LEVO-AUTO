#!/usr/bin/env bash
set -euo pipefail
: "${KS_PATH:?}" "${KS_STORE:?}" "${KS_ALIAS:?}" "${KS_PASS:?}"
source diagnostics/sdk.env
tools="$(find "$ANDROID_SDK_ROOT/build-tools" -name d8 -type f | sort -V | tail -1)"
tools="$(dirname "$tools")"
android="$ANDROID_SDK_ROOT/platforms/android-$SDK/android.jar"
test -f "$android"
for t in aapt2 d8 zipalign apksigner; do test -x "$tools/$t"; done
target=tr.levo.fermata
[[ "$VARIANT" != auto ]] || target+=.auto
mkdir -p test-bin/classes test-bin/dex test-bin/assets
python3 overlay/tests/runtime/make_music_fixture.py test-bin/assets
cat > test-bin/AndroidManifest.xml <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="tr.levo.fermata.testharness" android:versionCode="1" android:versionName="1">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
<application android:label="LEVO runtime tests" android:hasCode="true">
 <service android:name=".FixtureMediaService" android:label="LEVO Test Music Provider" android:exported="true">
  <intent-filter><action android:name="android.media.browse.MediaBrowserService"/></intent-filter>
 </service>
</application>
<instrumentation android:name=".Smoke" android:targetPackage="$target" android:label="LEVO runtime tests"/>
</manifest>
XML
javac -source 8 -target 8 -classpath "$android" -d test-bin/classes overlay/tests/runtime/Smoke.java overlay/tests/runtime/FixtureMediaService.java
jar cf test-bin/test.jar -C test-bin/classes .
"$tools/d8" --min-api 26 --lib "$android" --output test-bin/dex test-bin/test.jar
"$tools/aapt2" link -A test-bin/assets -I "$android" --manifest test-bin/AndroidManifest.xml -o test-bin/test-unsigned.apk
zip -j test-bin/test-unsigned.apk test-bin/dex/classes.dex
"$tools/zipalign" -f 4 test-bin/test-unsigned.apk test-bin/test-aligned.apk
"$tools/apksigner" sign --ks "$KS_PATH" --ks-pass env:KS_STORE --key-pass env:KS_PASS --ks-key-alias "$KS_ALIAS" --out test-bin/test-signed.apk test-bin/test-aligned.apk
"$tools/apksigner" verify --verbose --print-certs test-bin/test-signed.apk > diagnostics/harness-signature.log
