#!/bin/bash
# Builds dist/Yerel-Panel-Mac-<version>.zip: Yerel Panel.app, the tablet APK (if built), install notes and the
# uninstaller. The app's version carries a hash of its agent files, so any code change counts as an update.
#   packaging/macos/build.sh [--wheels DIR]   (DIR: optional offline Python wheels to bundle)
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
OUT="$ROOT/dist"
WHEELS=""
if [ "${1:-}" = "--wheels" ]; then WHEELS="$2"; fi

PRODUCT="$(grep -o 'version-name [0-9.]*' "$ROOT/android/build.sh" | awk '{print $2}')"
STAGE="$OUT/Yerel Panel"
APP="$STAGE/Yerel Panel.app"
PAYLOAD="$APP/Contents/Resources/payload"
rm -rf "$STAGE"
mkdir -p "$APP/Contents/MacOS" "$PAYLOAD"

rsync -a --exclude '__pycache__' --exclude '*.pyc' --exclude '.gitkeep' "$ROOT/agent" "$ROOT/gui" "$PAYLOAD/"
cp "$ROOT/README.md" "$PAYLOAD/"
HASH="$(cd "$PAYLOAD" && find . -type f -print0 | sort -z | xargs -0 shasum -a 256 | shasum -a 256 | cut -c1-10)"
VERSION="$PRODUCT+$HASH"
printf '%s\n' "$VERSION" > "$PAYLOAD/VERSION"

cp "$HERE/launcher.sh" "$APP/Contents/MacOS/Yerel Panel"
chmod 755 "$APP/Contents/MacOS/Yerel Panel"
if [ -n "$WHEELS" ]; then
  mkdir -p "$APP/Contents/Resources/wheels"
  cp "$WHEELS"/*.whl "$APP/Contents/Resources/wheels/"
fi
cat > "$APP/Contents/Info.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleName</key><string>Yerel Panel</string>
  <key>CFBundleDisplayName</key><string>Yerel Panel</string>
  <key>CFBundleIdentifier</key><string>tr.yerelpanel.mac</string>
  <key>CFBundleExecutable</key><string>Yerel Panel</string>
  <key>CFBundlePackageType</key><string>APPL</string>
  <key>CFBundleShortVersionString</key><string>$PRODUCT</string>
  <key>CFBundleVersion</key><string>$VERSION</string>
  <key>LSMinimumSystemVersion</key><string>11.0</string>
  <key>LSUIElement</key><true/>
  <key>NSHumanReadableCopyright</key><string>Yerel Panel</string>
</dict>
</plist>
PLIST
codesign --force --deep --sign - "$APP" >/dev/null 2>&1 || echo "Uyarı: ad-hoc imza atılamadı."

cp "$HERE/KURULUM.md" "$STAGE/KURULUM.md"
cp "$HERE/uninstall.command" "$STAGE/Yerel Panel Kaldır.command"
chmod 755 "$STAGE/Yerel Panel Kaldır.command"
[ -f "$ROOT/android/build/Yerel-Panel.apk" ] && cp "$ROOT/android/build/Yerel-Panel.apk" "$STAGE/"

ZIP="$OUT/Yerel-Panel-Mac-$PRODUCT.zip"
rm -f "$ZIP"
(cd "$OUT" && ditto -c -k --keepParent "Yerel Panel" "$ZIP")
echo "$ZIP ($VERSION)"
