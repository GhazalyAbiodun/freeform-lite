#!/data/data/com.termux/files/usr/bin/bash
set -e
cd "$(dirname "$0")"
rm -rf build
mkdir -p build/classes build/gen

AJAR=/data/data/com.termux/files/usr/share/java/android.jar

echo "[1/6] compile resources"
aapt2 compile --dir res -o build/res.flata

echo "[2/6] link resources + manifest"
aapt2 link -o build/base.apk -I framework-res.apk \
    --manifest AndroidManifest.xml \
    --java build/gen \
    build/res.flata \
    --min-sdk-version 24 --target-sdk-version 28

echo "[3/6] compile java"
javac --release 8 -classpath "$AJAR" -d build/classes \
    $(find src -name '*.java') \
    $(find build/gen -name 'R.java')

echo "[4/6] dex"
dx --dex --output=build/classes.dex build/classes

echo "[5/6] package"
cp build/base.apk build/unsigned.apk
(cd build && zip -q -u unsigned.apk classes.dex)

echo "[6/6] sign"
if [ ! -f debug.jks ]; then
    keytool -genkeypair -keystore debug.jks -alias freform \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass android -keypass android \
        -dname "CN=Freeform Lite, OU=OpenCode, O=OpenCode, L=NA, ST=NA, C=NG" >/dev/null 2>&1
fi
apksigner sign --ks debug.jks \
    --ks-pass pass:android --key-pass pass:android \
    --min-sdk-version 24 \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out freeform-lite.apk build/unsigned.apk

ls -lh freeform-lite.apk
echo "BUILD OK"
