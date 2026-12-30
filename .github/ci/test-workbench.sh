#!/usr/bin/env bash
set -euo pipefail

# Run from the repository root with the JDK used to start Eclipse.
tests=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
arch=$(uname -m)
case $arch in
    aarch64) sha=4f2c144444d1717c7b2b67fddc9a006236432337595833424527f551e0bfe35ef347500597b2ed9a8c37300100c26042317572e6424b099f993192c9c7affdf2 ;;
    x86_64) sha=65457ef8d0d7bf17b40bbd9cc954b6ede7a4eb8983c9cfda842c31493402762f19a3ff8004a45180d5f74e78527639a88084c222384c4c20d3ae5aeb5d5934be ;;
    *) echo "Unsupported Eclipse architecture: $arch" >&2; exit 1 ;;
esac
archive=${ECLIPSE_JEE_ARCHIVE:-$work/jee.tar.gz}
if [[ -z ${ECLIPSE_JEE_ARCHIVE:-} ]]; then
    curl -fsSL --max-time 300 -o "$archive" \
        "https://archive.eclipse.org/technology/epp/downloads/release/2026-06/R/eclipse-jee-2026-06-R-linux-gtk-$arch.tar.gz"
fi
echo "$sha  $archive" | sha512sum --check
tar xzf "$archive" -C "$work"
product=$work/eclipse
info=$product/configuration/org.eclipse.equinox.simpleconfigurator/bundles.info
libs=$(find "$product/plugins" -name '*.jar' -print | paste -sd: -)
for id in egovframework.{dev.imp.core,dev.imp.ide,boot.dev.imp.ide,bdev.imp.ide,mdev.imp.ide,hdev.imp.ide}; do
    echo "Compiling $id"
    version=$(sed -n 's/^Bundle-Version: //p' "$id/META-INF/MANIFEST.MF")
    bundle=$product/plugins/${id}_$version
    out=$work/$id
    mkdir -p "$bundle" "$out"
    for item in META-INF plugin.xml plugin.properties lib examples icons about.ini; do
        if [[ -e $id/$item ]]; then cp -a "$id/$item" "$bundle/"; fi
    done
    find "$id/src" -name '*.java' > "$work/sources"
    javac --release 21 -encoding UTF-8 -proc:none -nowarn -cp "$libs:$bundle/lib/*" -d "$out" @"$work/sources"
    (cd "$id/src"; find . -type f ! -name '*.java' -exec cp --parents -t "$out" '{}' +)
    if [[ $id == egovframework.dev.imp.core ]]; then
        cp -r "$out/." "$bundle/"
    else
        jar cf "$bundle/${id//./-}.jar" -C "$out" .
    fi
    libs="$out:$bundle/lib/*:$libs"
    echo "$id,$version,plugins/${id}_$version/,4,false" >> "$info"
done

probe=$product/plugins/local.wizard.test_1.0.0
mkdir -p "$probe/META-INF"
cat > "$probe/META-INF/MANIFEST.MF" <<'EOF'
Manifest-Version: 1.0
Bundle-ManifestVersion: 2
Bundle-SymbolicName: local.wizard.test;singleton:=true
Bundle-Version: 1.0.0
Require-Bundle: org.eclipse.ui,org.eclipse.core.runtime,org.eclipse.core.resources,org.eclipse.swt,org.eclipse.jface

EOF
cat > "$probe/plugin.xml" <<'EOF'
<plugin><extension point="org.eclipse.ui.startup"><startup class="local.WizardInputTest"/></extension></plugin>
EOF
echo 'local.wizard.test,1.0.0,plugins/local.wizard.test_1.0.0/,4,false' >> "$info"
javac --release 21 -proc:none -cp "$libs" -d "$probe" "$tests/WizardInputTest.java"

export HOME=$work/home GDK_BACKEND=x11 NO_AT_BRIDGE=1 GTK_USE_PORTAL=0
settings=$work/ws/.metadata/.plugins/org.eclipse.core.runtime/.settings
mkdir -p "$settings" "$HOME/.m2" "$HOME/.config/gtk-3.0"
printf '[Settings]\ngtk-enable-animations=false\n' > "$HOME/.config/gtk-3.0/settings.ini"
echo '<settings><offline>true</offline></settings>' > "$HOME/.m2/settings.xml"
printf 'eclipse.preferences.version=1\nshowIntro=false\n' > "$settings/org.eclipse.ui.prefs"
printf 'eclipse.preferences.version=1\nSWITCH_PERSPECTIVE_ON_PROJECT_CREATION=never\n' > "$settings/org.eclipse.ui.ide.prefs"
status=0
(cd "$work" || exit 1
timeout -k 10 150 xvfb-run -a -s '-screen 0 1680x1200x24' dbus-run-session -- bash -c '
    openbox >/dev/null 2>&1 &
    exec ./eclipse/eclipse -nosplash -consoleLog -clean -nl en -vm "$JAVA_HOME/bin/java" -data "$PWD/ws" \
        -vmargs -Xmx1600m -Duser.home="$HOME" -Duser.language=en -Duser.country=US -XX:ActiveProcessorCount=4
' > workbench.log 2>&1 || { tail -100 workbench.log; exit 1; }
grep -q '^WIZARD PASS$' workbench.log || { tail -100 workbench.log; exit 1; }
grep '^WIZARD ' workbench.log
) || status=1

# Compile the other PDE projects against JEE and the model generator's extra APIs.
# These classes are not installed into the disposable workbench.
mkdir "$work/model"
model_api() {
    local jar="$work/model/${1##*/}.jar"
    curl -fsSL --max-time 60 -o "$jar" "$1.jar"
    echo "$2  $jar" | sha256sum --check
}
site=https://download.eclipse.org/releases/2026-06/202606101000/plugins
model_api "$site/org.eclipse.uml2.common_2.6.0.v20260601-1345" 64fab0ba7d7d93dc7bc4bfe04067bfd51679bd090fd015064a69aaea57b84986
model_api "$site/org.eclipse.uml2.types_2.6.0.v20260601-1345" 33b3ca3dadc170214aca04fb8e4d0a807d9a83bb99b08f169121d84e3ef33d5c
model_api "$site/org.eclipse.uml2.uml_5.6.0.v20260601-1345" 7a7bb3a53cb98ea9109690a87ce3353b384295546621718e7d0db55844e35e48
model_api https://takezoe.github.io/amateras-update-site/plugins/net.java.amateras.umleditor_2.2.0.202406292300 f6f3e179ed11b8f794284b51f93b9d58a8962001b416675c6cf4f010cb381ddc

# Compile prerequisites before consumers. The templates module is built by Maven.
for id in egovframework.{bdev.imp.confmngt,bdev.imp.batch,bdev.imp.batchnature,bdev.tst,dev.imp.codegen.template} \
          egovframework.*/src; do
    id=${id%/src}
    [[ -d $work/$id || $id == egovframework.dev.imp.templates ]] && continue
    echo "Compiling $id"
    src=$id/src
    if [[ -d $src/main/java ]]; then src=$src/main/java; fi
    find "$src" -name '*.java' > "$work/sources"
    # Match PDE's required plug-ins before local jars (including the legacy workbench API).
    javac --release 21 -encoding UTF-8 -proc:none -nowarn -cp "$libs:$work/model/*:$id/lib/*" \
        -d "$work/$id" @"$work/sources" || status=1
    libs="$work/$id:$libs"
done
exit "$status"
