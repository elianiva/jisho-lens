#!/usr/bin/env bash
# Installs the Blood compiler that workspace.blood pins into a directory, ~/blood by default,
# and downloads the packages that package.lock pins.
set -euo pipefail
version=0.0.25
dir="${1:-$HOME/blood}"

case "$(uname -s)-$(uname -m)" in
Linux-x86_64) name=linux-x86_64 sum=0c5e90877eda2a174500dbe02f37b35b0c5e771a7e60919b3eb42cb517fd7e84 ;;
Linux-aarch64) name=linux-arm64 sum=68a0dd09f4386ee8a39c4120857e015fc94afa1830ca98341bb7a0fb294b2249 ;;
Darwin-arm64) name=macos-arm64 sum=d480f13c805a11a829297fd5dcc9cb0cef71fbcbbacae87725dd3edaabdbe566 ;;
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
