#!/usr/bin/env bash
set -euo pipefail
: "${JAVA_HOME:?JDK dizinini JAVA_HOME ile belirt.}"
: "${ANDROID_JAR:?Android 35 android.jar dosyasını belirt.}"
: "${ANDROID_BUILD_TOOLS:?Android Build Tools 35 dizinini belirt.}"
: "${ZXING_JAR:?ZXing Core 3.5.3 JAR dosyasını belirt.}"
cd "$(dirname "$0")"
# One version for the whole project: ../VERSION (major.minor.patch); the version code keeps growing with it.
VERSION_NAME="$(tr -d '[:space:]' < ../VERSION)"
IFS=. read -r MAJOR MINOR PATCH <<< "$VERSION_NAME"
VERSION_CODE=$((MAJOR * 10000 + MINOR * 100 + PATCH))
mkdir -p build/classes build/dex build/generated
# Translations live with the management page; the APK carries the same tables.
mkdir -p assets/i18n
cp ../gui/i18n/*.json assets/i18n/
# License texts travel with the APK.
cp ../LICENSE assets/LICENSE.txt
cp ../THIRD_PARTY_NOTICES.md assets/THIRD_PARTY_NOTICES.md

"$ANDROID_BUILD_TOOLS/aapt2" compile --dir res -o build/resources.zip
"$ANDROID_BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest AndroidManifest.xml -A assets \
  --java build/generated --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" -o build/base.apk build/resources.zip

"$JAVA_HOME/bin/javac" -encoding UTF-8 --release 8 -classpath "$ANDROID_JAR:$ZXING_JAR" \
  -d build/classes build/generated/tr/yerelpanel/R.java src/tr/yerelpanel/*.java
"$ANDROID_BUILD_TOOLS/d8" --min-api 24 --lib "$ANDROID_JAR" --output build/dex \
  build/classes/tr/yerelpanel/*.class "$ZXING_JAR"
(cd build/dex && zip -q ../base.apk classes.dex)
"$ANDROID_BUILD_TOOLS/zipalign" -f 4 build/base.apk build/aligned.apk

# Releases are signed with the project's release key (KUMANDA_KEYSTORE + KUMANDA_KEYSTORE_PASSWORD, alias
# KUMANDA_KEY_ALIAS or "kumanda"); without it a local debug key is used, which installed releases will not accept.
if [[ -n "${KUMANDA_KEYSTORE:-}" ]]; then
  : "${KUMANDA_KEYSTORE_PASSWORD:?Sürüm anahtarı için KUMANDA_KEYSTORE_PASSWORD gerekli.}"
  "$ANDROID_BUILD_TOOLS/apksigner" sign --ks "$KUMANDA_KEYSTORE" --ks-key-alias "${KUMANDA_KEY_ALIAS:-kumanda}" \
    --ks-pass env:KUMANDA_KEYSTORE_PASSWORD --key-pass env:KUMANDA_KEYSTORE_PASSWORD \
    --out build/Yerel-Panel.apk build/aligned.apk
else
  if [[ ! -f build/debug.jks ]]; then
    "$JAVA_HOME/bin/keytool" -genkeypair -keystore build/debug.jks -storepass android \
      -keypass android -alias androiddebugkey -dname 'CN=Kumanda Debug' \
      -keyalg RSA -keysize 2048 -validity 3650
  fi
  "$ANDROID_BUILD_TOOLS/apksigner" sign --ks build/debug.jks --ks-pass pass:android \
    --key-pass pass:android --out build/Yerel-Panel.apk build/aligned.apk
fi
echo "APK $VERSION_NAME ($VERSION_CODE)"
"$ANDROID_BUILD_TOOLS/apksigner" verify build/Yerel-Panel.apk
