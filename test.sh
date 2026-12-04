#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac --release 8 -d "$tmp" app/src/main/java/io/github/adbguard/tv/RepairPolicy.java tests/PolicyTest.java
java -cp "$tmp" io.github.adbguard.tv.PolicyTest
