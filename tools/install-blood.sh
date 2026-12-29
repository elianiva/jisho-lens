#!/usr/bin/env bash
# Installs the Blood compiler that workspace.blood pins into a directory, ~/blood by default,
# and downloads the packages that package.lock pins.
set -euo pipefail
version=0.0.26
dir="${1:-$HOME/blood}"

case "$(uname -s)-$(uname -m)" in
Linux-x86_64) name=linux-x86_64 sum=48d8559540831112ae35d5699db990eec5176566eee8e3ac29505fd34e62c1e6 ;;
Linux-aarch64) name=linux-arm64 sum=5dfb7513c951b806aa32caf6c2bfedefd07e509571634624f5f27062ad219870 ;;
Darwin-arm64) name=macos-arm64 sum=d057a989731a975d68da322a5cee546b72dff5a0553ae9a7df0bf3cdbe2bf028 ;;
*) echo "Blood has no compiler for $(uname -sm)" >&2; exit 1 ;;
esac

if [ "$(cat "$dir/.version" 2>/dev/null)" != "$version" ]; then
    tmp="$(mktemp -d)"
    trap 'rm -rf "$tmp"' EXIT
    curl -fsSL "https://github.com/anomalyco/blood/releases/download/v$version/blood-$version-$name.tar.gz" -o "$tmp/blood.tar.gz"
    if command -v sha256sum >/dev/null; then sha256sum -c - <<<"$sum  $tmp/blood.tar.gz" >/dev/null
    else shasum -a 256 -c - <<<"$sum  $tmp/blood.tar.gz" >/dev/null; fi
    mkdir -p "$dir"
    tar -xzf "$tmp/blood.tar.gz" -C "$dir"
    echo "$version" > "$dir/.version"
fi
blood="$(cd "$dir" && pwd)/blood"
cd "$(dirname "$0")/.."
"$blood" pkg fetch
