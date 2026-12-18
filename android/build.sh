#!/bin/bash
# Builds Dushyant's Demeter APK from proj/ with the Debian/Ubuntu Android tools unpacked in root/
set -e
R=/home/claude/apk/root; BT=$R/usr/lib/android-sdk/build-tools/debian; J=$R/usr/lib/android-sdk/platforms/android-23/android.jar
export LD_LIBRARY_PATH=$R/usr/lib:$R/usr/lib/x86_64-linux-gnu:$R/usr/lib/x86_64-linux-gnu/android
cd /home/claude/apk/proj
rm -rf out && mkdir -p out/classes
mkdir -p out/gen && $BT/aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -A assets -I $J -F out/res.apk
javac -source 8 -target 8 -bootclasspath $J -Xlint:-options -d out/classes src/app/demeter/plantpanel/*.java out/gen/app/demeter/plantpanel/R.java 2>&1 | grep -v -E "Picked up|^warning: \[options\]" || true
ls out/classes/app/demeter/plantpanel/ >/dev/null
java -jar $R/usr/share/java/com.android.dx.jar --dex --min-sdk-version=21 --output=out/classes.dex out/classes 2>&1 | grep -v "Picked up" || true
cp out/res.apk out/unsigned.apk && (cd out && zip -q -j unsigned.apk classes.dex)
$BT/zipalign -p -f 4 out/unsigned.apk out/aligned.apk
java -jar $R/usr/share/java/apksigner.jar sign --ks /home/claude/apk/keys/demeter.jks --ks-pass file:/home/claude/apk/keys/pass.txt --ks-key-alias demeter --min-sdk-version 21 --out out/DushyantsDemeter.apk out/aligned.apk 2>&1 | grep -v "Picked up" || true
java -jar $R/usr/share/java/apksigner.jar verify -v --min-sdk-version 21 out/DushyantsDemeter.apk 2>&1 | grep -E "^Verifies|Verified using v[123]" | grep -v "Picked up"
$BT/aapt dump badging out/DushyantsDemeter.apk 2>/dev/null | grep -E "^package|application-label:|sdkVersion|targetSdk|uses-permission|leanback|banner" | head -12
ls -la out/DushyantsDemeter.apk
