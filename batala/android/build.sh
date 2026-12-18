#!/bin/bash
# Builds the Batala CBG APK from proj/ with Ubuntu's Android tools (aapt, dalvik-exchange, zipalign, apksigner, android-sdk-platform-23)
set -e
J=/usr/lib/android-sdk/platforms/android-23/android.jar
cd /home/claude/apk/proj
cp /home/claude/batala/index.html assets/panel.html
rm -rf out && mkdir -p out/classes out/gen
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -A assets -I $J -F out/res.apk
javac -source 8 -target 8 -bootclasspath $J -Xlint:-options -d out/classes src/app/greenedge/batala/*.java out/gen/app/greenedge/batala/R.java 2>&1 | grep -v -E "Picked up|^warning: \[options\]" || true
ls out/classes/app/greenedge/batala/ >/dev/null
dalvik-exchange --dex --min-sdk-version=21 --output=out/classes.dex out/classes 2>&1 | grep -v "Picked up" || true
cp out/res.apk out/unsigned.apk && (cd out && zip -q -j unsigned.apk classes.dex)
zipalign -p -f 4 out/unsigned.apk out/aligned.apk
apksigner sign --ks /home/claude/apk/keys/batala.jks --ks-pass file:/home/claude/apk/keys/pass.txt --ks-key-alias batala --min-sdk-version 21 --out out/BatalaCBG.apk out/aligned.apk 2>&1 | grep -v "Picked up" || true
apksigner verify -v --min-sdk-version 21 out/BatalaCBG.apk 2>&1 | grep -E "^Verifies|Verified using v[123]" | grep -v "Picked up"
aapt dump badging out/BatalaCBG.apk 2>/dev/null | grep -E "^package|application-label:|sdkVersion|targetSdk|leanback|banner" | head -8
ls -la out/BatalaCBG.apk
