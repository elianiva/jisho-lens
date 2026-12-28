#!/usr/bin/env bash
# Downloads Zen Maru Gothic Bold, the headword font, into build/fonts, as the Android app
# downloads it on first start. The Allo cuts in apps/desktop/fonts ship in the repository.
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p build/fonts
out=build/fonts/zen-maru-gothic-bold.ttf
[ -s "$out" ] || curl -fsSL https://raw.githubusercontent.com/google/fonts/main/ofl/zenmarugothic/ZenMaruGothic-Bold.ttf -o "$out"
