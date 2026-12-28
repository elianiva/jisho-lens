#!/usr/bin/env bash
# Writes the ONNX Runtime library that the tests of ocr/ load to ocr/build/libonnxruntime.so, for Linux on x86_64.
# Elsewhere, download the library yourself and name it in ONNXRUNTIME_LIB.
set -euo pipefail
cd "$(dirname "$0")/.."
version=1.32.0
sum=bb169b7e374731730d2ae406fb39de7be4b315f413a9132efe896261c31bb503

[ "$(uname -sm)" = "Linux x86_64" ] || { echo "$0 supports Linux on x86_64 only" >&2; exit 1; }
[ "$(cat build/onnxruntime.version 2>/dev/null)" = "$version" ] && exit 0
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
curl -fsSL "https://github.com/microsoft/onnxruntime/releases/download/v$version/onnxruntime-linux-x64-$version.tgz" -o "$tmp/ort.tgz"
sha256sum -c - <<<"$sum  $tmp/ort.tgz" >/dev/null
tar -xzf "$tmp/ort.tgz" -C "$tmp"
mkdir -p build
cp "$tmp/onnxruntime-linux-x64-$version/lib/libonnxruntime.so.$version" build/libonnxruntime.so
echo "$version" > build/onnxruntime.version
