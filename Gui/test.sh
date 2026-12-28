#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
build_dir=$(mktemp -d)
trap 'rm -rf "$build_dir"' EXIT
javac --release 11 -encoding UTF-8 -cp 'lib/*' -d "$build_dir" src/*.java tests/*.java
java -Djava.awt.headless=true -cp "$build_dir:lib/*" UiChecks
