#!/bin/bash
# Builds dist/Kumanda-Mac-<version>.zip: Kumanda.app, the tablet APK (if built), install notes and the
# uninstaller. The app's version carries a hash of its agent files, so any code change counts as an update.
#   packaging/macos/build.sh [--wheels DIR]   (DIR: optional offline Python wheels to bundle)
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
OUT="$ROOT/dist"
WHEELS=""
if [ "${1:-}" = "--wheels" ]; then WHEELS="$2"; fi

PRODUCT="$(grep -o 'version-name [0-9.]*' "$ROOT/android/build.sh" | awk '{print $2}')"
STAGE="$OUT/Kumanda"
APP="$STAGE/Kumanda.app"
PAYLOAD="$APP/Contents/Resources/payload"
rm -rf "$STAGE"
mkdir -p "$APP/Contents/MacOS" "$PAYLOAD"

rsync -a --exclude '__pycache__' --exclude '*.pyc' --exclude '.gitkeep' "$ROOT/agent" "$ROOT/gui" "$PAYLOAD/"
cp "$ROOT/README.md" "$PAYLOAD/"
HASH="$(cd "$PAYLOAD" && find . -type f -print0 | sort -z | xargs -0 shasum -a 256 | shasum -a 256 | cut -c1-10)"
VERSION="$PRODUCT+$HASH"
printf '%s\n' "$VERSION" > "$PAYLOAD/VERSION"

# App icon: render the brand SVG with Quick Look, then build an .icns with every size macOS asks for.
ICONWORK="$(mktemp -d)"
qlmanage -t -s 1024 -o "$ICONWORK" "$HERE/../brand/kumanda.svg" >/dev/null 2>&1
ICONSET="$ICONWORK/Kumanda.iconset"
mkdir -p "$ICONSET"
for size in 16 32 128 256 512; do
  sips -z $size $size "$ICONWORK/kumanda.svg.png" --out "$ICONSET/icon_${size}x${size}.png" >/dev/null
  sips -z $((size * 2)) $((size * 2)) "$ICONWORK/kumanda.svg.png" --out "$ICONSET/icon_${size}x${size}@2x.png" >/dev/null
done
iconutil -c icns "$ICONSET" -o "$APP/Contents/Resources/Kumanda.icns"
rm -rf "$ICONWORK"

cp "$HERE/launcher.sh" "$APP/Contents/MacOS/Kumanda"
chmod 755 "$APP/Contents/MacOS/Kumanda"
if [ -n "$WHEELS" ]; then
  mkdir -p "$APP/Contents/Resources/wheels"
  cp "$WHEELS"/*.whl "$APP/Contents/Resources/wheels/"
fi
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
codesign --force --deep --sign - "$APP" >/dev/null 2>&1 || echo "Uyarı: ad-hoc imza atılamadı."

cp "$HERE/KURULUM.md" "$STAGE/KURULUM.md"
cp "$HERE/uninstall.command" "$STAGE/Kumanda Kaldır.command"
chmod 755 "$STAGE/Kumanda Kaldır.command"
[ -f "$ROOT/android/build/Yerel-Panel.apk" ] && cp "$ROOT/android/build/Yerel-Panel.apk" "$STAGE/Kumanda.apk"

ZIP="$OUT/Kumanda-Mac-$PRODUCT.zip"
rm -f "$ZIP"
(cd "$OUT" && ditto -c -k --keepParent "Kumanda" "$ZIP")
echo "$ZIP ($VERSION)"
