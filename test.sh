#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
jdk="${JDK:-../../dev-toolchain/jdk8u504-b01/bin}"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
"$jdk/javac" -cp build -d "$tmp" tests/ProtocolTest.java
"$jdk/java" -cp "$tmp:build" boldhttps.ProtocolTest
python3 tests/check_package.py
mkdir "$tmp/BlackBerry"
python3 out/setup_https.py "$tmp"
test "$(stat -c %s "$tmp/BlackBerry/boldmail.bin")" = 48
timeout 140 python3 tests/smtp_tls.py
