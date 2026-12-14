#!/usr/bin/env bash
# Runs the calculator maths checks on a plain JVM. Needs only a JDK, no Android SDK.
set -euo pipefail

cd "$(dirname "$0")"
rm -rf build/test
mkdir -p build/test
javac -encoding UTF-8 -d build/test \
    src/com/salaryhike/calculator/HikeCalculator.java test/CalcTest.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp build/test CalcTest
