#!/bin/bash
# Builds dist/Kumanda-<version>.dmg (and a .zip): Kumanda.app, the tablet APK (if built), install notes and the
# uninstaller. The app's version carries a hash of its agent files, launcher and helper, so any change counts as
# an update. "Kumanda Agent.app" inside the app is the helper the background service runs; it is built so its
# signature stays the same between releases, which keeps the macOS permissions granted to it.
# The app carries its own Python for Apple Silicon and Intel (see prepare_runtime.sh), so a Mac needs neither
# Python nor an internet connection to install it. KUMANDA_RUNTIME_CACHE picks where the runtimes are kept.
#   packaging/macos/build.sh
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
OUT="$ROOT/dist"
RUNTIME_CACHE="${KUMANDA_RUNTIME_CACHE:-$ROOT/build/python-runtime}"
"$HERE/prepare_runtime.sh" "$RUNTIME_CACHE"

PRODUCT="$(tr -d '[:space:]' < "$ROOT/VERSION")"
STAGE="$OUT/Kumanda"
APP="$STAGE/Kumanda.app"
PAYLOAD="$APP/Contents/Resources/payload"
rm -rf "$STAGE"
mkdir -p "$APP/Contents/MacOS" "$PAYLOAD"

rsync -a --exclude '__pycache__' --exclude '*.pyc' --exclude '.gitkeep' "$ROOT/agent" "$ROOT/gui" "$PAYLOAD/"
cp "$ROOT/README.md" "$ROOT/docs/GELISTIRME.md" "$PAYLOAD/"
HASH="$( (cd "$PAYLOAD" && find . -type f -print0 | sort -z | xargs -0 shasum -a 256; \
          shasum -a 256 "$HERE/launcher.sh" "$HERE/agent_helper.c" | awk '{print $1}'; cat "$RUNTIME_CACHE/STAMP") \
          | shasum -a 256 | cut -c1-10)"
VERSION="$PRODUCT+$HASH"
printf '%s\n' "$VERSION" > "$PAYLOAD/VERSION"

# App icon: render the brand SVG with Quick Look, then build an .icns with every size macOS asks for.
ICONWORK="$(mktemp -d)"
# The committed 1024 px render is used as is; Quick Look draws it only when it is missing (it needs a GUI session).
if [ -f "$HERE/../brand/kumanda-1024.png" ]; then
  cp "$HERE/../brand/kumanda-1024.png" "$ICONWORK/kumanda.svg.png"
else
  qlmanage -t -s 1024 -o "$ICONWORK" "$HERE/../brand/kumanda.svg" >/dev/null 2>&1
fi
ICONSET="$ICONWORK/Kumanda.iconset"
mkdir -p "$ICONSET"
for size in 16 32 128 256 512; do
  sips -z $size $size "$ICONWORK/kumanda.svg.png" --out "$ICONSET/icon_${size}x${size}.png" >/dev/null
  sips -z $((size * 2)) $((size * 2)) "$ICONWORK/kumanda.svg.png" --out "$ICONSET/icon_${size}x${size}@2x.png" >/dev/null
done
iconutil -c icns "$ICONSET" -o "$APP/Contents/Resources/Kumanda.icns"
rm -rf "$ICONWORK"

# Helper app: the background service starts Python through it, so macOS shows "Kumanda" in permission prompts
# and Login Items. Its own version never changes with the payload, keeping its signature stable.
HELPER="$APP/Contents/Helpers/Kumanda Agent.app"
mkdir -p "$HELPER/Contents/MacOS" "$HELPER/Contents/Resources"
# macOS ties granted permissions to the helper's exact bytes (its ad-hoc signature hash), and another compiler or
# icon tool would change them. So packaging/macos/helper holds the released build of agent_helper.c and its icon;
# KUMANDA_REBUILD_HELPER=1 compiles a new one (users then grant the permissions once more).
if [ "${KUMANDA_REBUILD_HELPER:-0}" = 1 ] || [ ! -f "$HERE/helper/Kumanda Agent" ]; then
  clang -O2 -Wall -arch arm64 -arch x86_64 -mmacosx-version-min=11.0 \
    -o "$HELPER/Contents/MacOS/Kumanda Agent" "$HERE/agent_helper.c"
  cp "$APP/Contents/Resources/Kumanda.icns" "$HELPER/Contents/Resources/Kumanda.icns"
else
  cp "$HERE/helper/Kumanda Agent" "$HELPER/Contents/MacOS/Kumanda Agent"
  cp "$HERE/helper/Kumanda.icns" "$HELPER/Contents/Resources/Kumanda.icns"
fi
cat > "$HELPER/Contents/Info.plist" <<HELPERPLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleName</key><string>Kumanda</string>
  <key>CFBundleDisplayName</key><string>Kumanda</string>
  <key>CFBundleIdentifier</key><string>tr.yerelpanel.agent</string>
  <key>CFBundleExecutable</key><string>Kumanda Agent</string>
  <key>CFBundleIconFile</key><string>Kumanda</string>
  <key>CFBundlePackageType</key><string>APPL</string>
  <key>CFBundleShortVersionString</key><string>1</string>
  <key>CFBundleVersion</key><string>1</string>
  <key>LSMinimumSystemVersion</key><string>11.0</string>
  <key>LSBackgroundOnly</key><true/>
  <key>NSLocalNetworkUsageDescription</key><string>Kumanda, eşleştirilmiş tabletlerin bu Mac’i yerel ağda bulup bağlanması için yerel ağı kullanır.</string>
  <key>NSAppleEventsUsageDescription</key><string>Kumanda, Touch Bar tuşlarını öndeki uygulamaya iletmek için System Events’i kullanır.</string>
  <key>NSBonjourServices</key><array><string>_yerelpanel._tcp</string></array>
</dict>
</plist>
HELPERPLIST
codesign --force --sign - --identifier tr.yerelpanel.agent "$HELPER" >/dev/null

cp "$HERE/launcher.sh" "$APP/Contents/MacOS/Kumanda"
chmod 755 "$APP/Contents/MacOS/Kumanda"
for arch in arm64 x86_64; do
  mkdir -p "$APP/Contents/Resources/runtime/$arch"
  ditto "$RUNTIME_CACHE/$arch/python" "$APP/Contents/Resources/runtime/$arch/python"
done
cat > "$APP/Contents/Info.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleName</key><string>Kumanda</string>
  <key>CFBundleDisplayName</key><string>Kumanda</string>
  <key>CFBundleIdentifier</key><string>tr.yerelpanel.mac</string>
  <key>CFBundleExecutable</key><string>Kumanda</string>
  <key>CFBundleIconFile</key><string>Kumanda</string>
  <key>CFBundlePackageType</key><string>APPL</string>
  <key>CFBundleShortVersionString</key><string>$PRODUCT</string>
  <key>CFBundleVersion</key><string>$VERSION</string>
  <key>LSMinimumSystemVersion</key><string>11.0</string>
  <key>LSUIElement</key><true/>
  <key>NSHumanReadableCopyright</key><string>Kumanda · Mac’in kumandası, masandaki tablette.</string>
</dict>
</plist>
PLIST
# The helper is already signed; signing the app seals it without re-signing it.
codesign --force --sign - --identifier tr.yerelpanel.mac "$APP" >/dev/null 2>&1 || echo "Uyarı: ad-hoc imza atılamadı."

cp "$HERE/KURULUM.md" "$STAGE/KURULUM.md"
cp "$ROOT/LICENSE" "$STAGE/LICENSE.txt"
cp "$ROOT/THIRD_PARTY_NOTICES.md" "$STAGE/THIRD_PARTY_NOTICES.md"
cp "$HERE/uninstall.command" "$STAGE/Kumanda Kaldır.command"
chmod 755 "$STAGE/Kumanda Kaldır.command"
[ -f "$ROOT/android/build/Yerel-Panel.apk" ] && cp "$ROOT/android/build/Yerel-Panel.apk" "$STAGE/Kumanda.apk"
[ -f "$ROOT/android/build/Yerel-Panel.apk" ] && cp "$ROOT/android/build/Yerel-Panel.apk" "$OUT/Kumanda-$PRODUCT.apk"

ZIP="$OUT/Kumanda-Mac-$PRODUCT.zip"
rm -f "$ZIP"
(cd "$OUT" && ditto -c -k --keepParent "Kumanda" "$ZIP")

# Disk image: the usual window with the app next to a link to Applications.
DMG="$OUT/Kumanda-$PRODUCT.dmg"
DMGROOT="$(mktemp -d)/Kumanda"
mkdir -p "$DMGROOT"
ditto "$STAGE" "$DMGROOT"
ln -s /Applications "$DMGROOT/Applications"
rm -f "$DMG"
hdiutil create -quiet -volname "Kumanda $PRODUCT" -srcfolder "$DMGROOT" -fs HFS+ -format UDZO -ov "$DMG"
rm -rf "$(dirname "$DMGROOT")"
echo "$DMG ($VERSION)"
echo "$ZIP"
