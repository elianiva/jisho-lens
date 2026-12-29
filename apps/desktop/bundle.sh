#!/usr/bin/env bash
# Builds "Jisho Lens.app" for macOS on Apple silicon and zips it as
# jisho-lens-VERSION-macos-arm64.zip in OUT. The app finds its tokenizer model, OCR models,
# ONNX Runtime, and fonts in Contents/Resources. It is signed ad hoc, not with a Developer ID.
#
# Usage: apps/desktop/bundle.sh VERSION OUT
set -euo pipefail
version="$1"
out="$(mkdir -p "$2" && cd "$2" && pwd)"
cd "$(dirname "$0")/../.."
blood="${BLOOD:-$HOME/blood/blood}"

[ "$(uname -sm)" = "Darwin arm64" ] || { echo "$0 builds on macOS on Apple silicon only" >&2; exit 1; }
core/tools/model.sh
ocr/scripts/runtime.sh
apps/desktop/fonts.sh

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
app="$tmp/Jisho Lens.app"
mkdir -p "$app/Contents/MacOS" "$app/Contents/Resources/fonts"
"$blood" build jisho.desktop.main -o "$app/Contents/MacOS/jisho-lens"
cp core/build/ipadic.bin ocr/build/libonnxruntime.dylib "$app/Contents/Resources/"
cp -R apps/android/src/main/assets/ocr "$app/Contents/Resources/ocr"
cp apps/desktop/fonts/*.ttf build/fonts/zen-maru-gothic-bold.ttf "$app/Contents/Resources/fonts/"
# icon.png is icon.svg rendered at 1024 px. iconutil wants every size from 16 to 512 at 1x and 2x.
iconset="$tmp/AppIcon.iconset"
mkdir "$iconset"
for size in 16 32 128 256 512; do
    sips -z "$size" "$size" apps/desktop/icon.png --out "$iconset/icon_${size}x${size}.png" >/dev/null
    sips -z $((size * 2)) $((size * 2)) apps/desktop/icon.png --out "$iconset/icon_${size}x${size}@2x.png" >/dev/null
done
iconutil -c icns "$iconset" -o "$app/Contents/Resources/AppIcon.icns"
cat > "$app/Contents/Info.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>CFBundleName</key><string>Jisho Lens</string>
    <key>CFBundleDisplayName</key><string>Jisho Lens</string>
    <key>CFBundleIdentifier</key><string>com.elianiva.jisholens.desktop</string>
    <key>CFBundleExecutable</key><string>jisho-lens</string>
    <key>CFBundlePackageType</key><string>APPL</string>
    <key>CFBundleIconFile</key><string>AppIcon</string>
    <key>CFBundleShortVersionString</key><string>$version</string>
    <key>CFBundleVersion</key><string>$version</string>
    <key>NSHighResolutionCapable</key><true/>
</dict>
</plist>
PLIST
# macOS refuses to run arm64 code without a signature, so the bundle gets an ad hoc one.
codesign --force --deep --sign - "$app"
codesign --verify --deep --strict "$app"
ditto -c -k --keepParent "$app" "$out/jisho-lens-$version-macos-arm64.zip"
echo "$out/jisho-lens-$version-macos-arm64.zip"
