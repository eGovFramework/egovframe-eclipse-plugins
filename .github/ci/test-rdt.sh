#!/usr/bin/env bash
set -euo pipefail

# Use the plug-in's JDOM and JUnit. Compile only the code reached by the standalone tests.
cd egovframework.rte.rdt
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mapfile -t tests < <(cd src/test/java && find . -name '*Test.java' -printf '%P\n' | sort)
javac --release 17 -encoding UTF-8 -proc:none -cp 'lib/*' -sourcepath src/main/java \
    -d "$out" "${tests[@]/#/src/test/java/}"
classes=("${tests[@]%.java}")
java -cp "$out:lib/*:src/main/resources:src/test/resources" org.junit.runner.JUnitCore "${classes[@]//\//.}"
