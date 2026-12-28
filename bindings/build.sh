#!/usr/bin/env bash
# Builds libjisho.so, the core and OCR behind JNI, under bindings/build.
# Gradle runs it when a build needs the library. The compiler takes up to 2 GB of memory beside
# Gradle's own, so on a small computer run it first. It does nothing when no source has changed.
#   bindings/build.sh host      for this computer, where the tests of :bindings run
#   bindings/build.sh android   for arm64 phones, with ANDROID_NDK_HOME or an NDK in the Android SDK
# BLOOD names the Blood compiler, which tools/install-blood.sh installs, and BLOOD_CC the C compiler for the host build.
set -euo pipefail
cd "$(dirname "$0")/.."
blood="${BLOOD:-$HOME/blood/blood}"

platform="${1:-}"
case "$platform" in
host) out=bindings/build/host ;;
android) out=bindings/build/android/arm64-v8a ;;
*) echo "usage: $0 host|android" >&2; exit 2 ;;
esac

sources="$(find core ocr bindings workspace.blood package.lock \( -name build -o -name src -o -name '*_tests.blood' \) -prune -o \
    -type f \( -name '*.blood' -o -name '*.c' -o -name build.sh -o -name package.lock \) -print | sort | xargs sha256sum)"
stamp="bindings/build/$platform.sources"
[ -f "$out/libjisho.so" ] && [ "$sources" = "$(cat "$stamp" 2>/dev/null)" ] && exit 0
mkdir -p "$out"

if [ "$platform" = host ]; then
    # The compiler takes no include path from outside a package, so a wrapper adds the JDK's.
    java="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"
    printf '#!/bin/sh\nexec "%s" "-I%s" "-I%s" "$@"\n' "${BLOOD_CC:-clang}" "$java/include" "$java/include/linux" > "$out/cc"
    chmod +x "$out/cc"
    BLOOD_CC="$PWD/$out/cc" "$blood" build jisho.bindings --emit cdylib -o "$out/libjisho.so"
else
    # Gradle finds the SDK in local.properties, so the compiler looks there too.
    if [ -z "${ANDROID_NDK_HOME:-}${ANDROID_HOME:-}" ] && [ -f local.properties ]; then
        ANDROID_HOME="$(sed -n 's/^sdk\.dir=//p' local.properties)"
        export ANDROID_HOME
    fi
    env -u BLOOD_CC "$blood" build jisho.bindings --emit cdylib --target android-arm64 -o "$out/libjisho.so"
fi
echo "$sources" > "$stamp"
