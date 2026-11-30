#!/usr/bin/env bash
set -euo pipefail
: "${JAVA_HOME:?JDK dizinini JAVA_HOME ile belirt.}"
: "${ANDROID_JAR:?Android 35 android.jar dosyasını belirt.}"
: "${ANDROID_BUILD_TOOLS:?Android Build Tools 35 dizinini belirt.}"
cd "$(dirname "$0")"
mkdir -p build/classes build/dex

"$JAVA_HOME/bin/javac" -encoding UTF-8 --release 8 -classpath "$ANDROID_JAR" \
  -d build/classes src/tr/yerelpanel/MainActivity.java
"$ANDROID_BUILD_TOOLS/d8" --min-api 23 --lib "$ANDROID_JAR" --output build/dex \
  build/classes/tr/yerelpanel/*.class
"$ANDROID_BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest AndroidManifest.xml \
  --version-code 1 --version-name 0.1.0 -o build/base.apk
(cd build/dex && zip -q ../base.apk classes.dex)
"$ANDROID_BUILD_TOOLS/zipalign" -f 4 build/base.apk build/aligned.apk

if [[ ! -f build/debug.jks ]]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore build/debug.jks -storepass android \
    -keypass android -alias androiddebugkey -dname 'CN=Yerel Panel Debug' \
    -keyalg RSA -keysize 2048 -validity 3650
fi
"$ANDROID_BUILD_TOOLS/apksigner" sign --ks build/debug.jks --ks-pass pass:android \
  --key-pass pass:android --out build/Yerel-Panel.apk build/aligned.apk
"$ANDROID_BUILD_TOOLS/apksigner" verify build/Yerel-Panel.apk
