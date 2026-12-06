#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
javac -d "$OUT" app/src/main/java/com/radioexplorer/app/{Dsp,RtlClient,FmScan}.java tests/RadioTests.java
java -cp "$OUT" com.radioexplorer.app.RadioTests
