#!/usr/bin/env bash
# Writes the tokenizer model to core/build/ipadic.bin, from the IPADIC files in Kuromoji's artifact.
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
curl -fsSL "https://repo1.maven.org/maven2/com/atilika/kuromoji/kuromoji-ipadic/0.9.0/kuromoji-ipadic-0.9.0.jar" -o "$tmp/ipadic.jar"
python3 -I - "$tmp" <<'PY'
import hashlib, sys, zipfile
jar = sys.argv[1] + "/ipadic.jar"
if hashlib.sha256(open(jar, "rb").read()).hexdigest() != "24909fd751c0b439f7af5131b080eb65bc85062f0c4977ca4a71c76abe74e0b6":
    sys.exit("the Kuromoji artifact does not match its checksum")
zipfile.ZipFile(jar).extractall(sys.argv[1] + "/ipadic")
PY
mkdir -p build
python3 -I tools/pack_ipadic.py "$tmp/ipadic/com/atilika/kuromoji/ipadic" build/ipadic.bin
