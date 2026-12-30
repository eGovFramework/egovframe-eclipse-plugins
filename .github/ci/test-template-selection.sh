#!/usr/bin/env bash
set -euo pipefail

# Run from the checkout being tested. Compile only the production pages and their dependencies.
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/lib" "$work/classes"

fetch() {
    local artifact=$1 version=$2 sha=$3 group=${4:-org/eclipse/platform}
    local jar="$work/lib/$artifact.jar"
    curl -fsSL --max-time 30 -o "$jar" \
        "https://repo.maven.apache.org/maven2/$group/$artifact/$version/$artifact-$version.jar"
    echo "$sha  $jar" | sha256sum --check --status || {
        echo "Checksum mismatch: $artifact $version" >&2
        exit 1
    }
}

case $(uname -m) in
    x86_64) fetch org.eclipse.swt.gtk.linux.x86_64 3.130.0 ee5b087aac353d507f80e586d5fc9adb62d510e327f252d707aa6c710d82fe33 ;;
    aarch64) fetch org.eclipse.swt.gtk.linux.aarch64 3.130.0 4e5df1a6717caefbc9a57ab1b12e5ab0920e1425b093b58968a02820e4f8d3e1 ;;
    *) echo "Unsupported SWT architecture: $(uname -m)" >&2; exit 1 ;;
esac
fetch org.eclipse.swt.svg 3.130.0 89670b2860b13e3bbf5309f4129bc664c7e2f0fb02edeacf1636070d31e4b7f2
fetch jsvg 1.7.2 5591409ef245e48004f0524790b7042cd239acc01327326cfd4edfa57f475f99 com/github/weisj
fetch org.eclipse.jface 3.37.0 2fed376ee7bec427299fe51fe1d863e35683dc8c92da7acc70938ce692e06e57
fetch org.eclipse.osgi 3.23.100 9164f40fd0b424caf21ca6518186d2af82691f2a8de452f8a7d290b955280a21
fetch org.eclipse.equinox.common 3.20.100 bb20b4d03ebebab03cbdf60bbfed92be0f7365646fd246cb252fe6dbb3ebd448
fetch org.eclipse.core.commands 3.12.400 d0838fc451335237203145ed5c08e7931236c351f0b86ee0bed418fe8b83fb1b
fetch org.eclipse.core.runtime 3.33.100 8bb3a4bb4e9657db954b522371bc9ba363175b697381f5e8bda919bc1dbd32dd
fetch org.eclipse.core.resources 3.22.200 0ab02f23810e0fce1ac95110ad7080a890471ed144ad32adbf228cdea59bf616
fetch org.eclipse.core.jobs 3.15.600 accfc3bd0749e9a603a16366bf8430ae1ed442cf8c172f7abbb4d3355c29f662
fetch org.eclipse.ui.workbench 3.135.100 a8b3d16bae5d361f9f9b2e1c1d5719c82a6dd6f97acdb5836c90f1446360f028

boot=egovframework.boot.dev.imp.ide
classic=egovframework.dev.imp.ide
tests=$(dirname "$0")
javac --release 17 -proc:none -encoding UTF-8 -cp "$work/lib/*" \
    -sourcepath "$tests:$boot/src:$classic/src:egovframework.dev.imp.core/src" \
    -d "$work/classes" "$tests/TemplateSelectionTest.java"

GDK_BACKEND=x11 NO_AT_BRIDGE=1 timeout 30s xvfb-run -a -s '-screen 0 1440x900x24' \
    java --enable-native-access=ALL-UNNAMED -Duser.language=en \
    -cp "$work/classes:$work/lib/*:$boot/src:$classic/src" TemplateSelectionTest "$boot" "$classic"
