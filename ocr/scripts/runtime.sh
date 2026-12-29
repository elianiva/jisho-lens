#!/usr/bin/env bash
# Writes the ONNX Runtime library that ocr/ loads to ocr/build: libonnxruntime.so on Linux on
# x86_64, and libonnxruntime.dylib on macOS on Apple silicon. Elsewhere, download the library
# yourself and name it in ONNXRUNTIME_LIB.
set -euo pipefail
cd "$(dirname "$0")/.."
version=1.32.0

case "$(uname -sm)" in
"Linux x86_64") name=linux-x64 lib="libonnxruntime.so.$version" out=libonnxruntime.so sum=bb169b7e374731730d2ae406fb39de7be4b315f413a9132efe896261c31bb503 ;;
"Darwin arm64") name=osx-arm64 lib="libonnxruntime.$version.dylib" out=libonnxruntime.dylib sum=8ddca23f532b9d4fbb279ba9b08dab6c0ac94fdc9aec2eb44a1db7049216c043 ;;
*) echo "$0 supports Linux on x86_64 and macOS on Apple silicon only" >&2; exit 1 ;;
esac

[ "$(cat build/onnxruntime.version 2>/dev/null)" = "$version" ] && [ -s "build/$out" ] && exit 0
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
curl -fsSL "https://github.com/microsoft/onnxruntime/releases/download/v$version/onnxruntime-$name-$version.tgz" -o "$tmp/ort.tgz"
if command -v sha256sum >/dev/null; then sha256sum -c - <<<"$sum  $tmp/ort.tgz" >/dev/null
else shasum -a 256 -c - <<<"$sum  $tmp/ort.tgz" >/dev/null; fi
tar -xzf "$tmp/ort.tgz" -C "$tmp"
mkdir -p build
# A Blood package loads only its own regular files, so this copies the library, not a link.
cp "$tmp/onnxruntime-$name-$version/lib/$lib" "build/$out"
echo "$version" > build/onnxruntime.version
