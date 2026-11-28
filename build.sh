#!/bin/bash
set -e
cd "$(dirname "$0")"
BT=/opt/android-sdk/build-tools/34.0.0
JAR=/opt/android-sdk/platforms/android-34/android.jar
KEY=keystore/gitpocket.jks
PASS=${GITPOCKET_KEY_PASS:-gitpocket-local}
NAME=GitPocket-v0.2.0

if [ ! -f "$KEY" ]; then
  echo "[0/6] generate local signing key"
  mkdir -p "$(dirname "$KEY")"
  keytool -genkeypair -keystore "$KEY" -alias gitpocket -keyalg RSA -keysize 2048 \
      -validity 10000 -storepass "$PASS" -keypass "$PASS" \
      -dname "CN=GitPocket,O=GitPocket,C=CN"
fi

rm -rf build
mkdir -p build/classes build/dex build/gen dist

echo "[1/6] compile resources"
aapt2 compile --dir res -o build/res.zip
aapt2 link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml \
    --java build/gen --min-sdk-version 24 --target-sdk-version 34 build/res.zip

echo "[2/6] javac"
find src -name '*.java' > build/sources.txt
javac -source 8 -target 8 -classpath "$JAR" -d build/classes \
    build/gen/com/gitpocket/app/R.java @build/sources.txt 2>&1 | grep -v 'bootstrap class path' || true

echo "[3/6] d8"
find build/classes -name '*.class' > build/classes.txt
"$BT/d8" --lib "$JAR" --min-api 24 --release --output build/dex @build/classes.txt

echo "[4/6] package"
(cd build/dex && zip -q ../base.apk classes.dex)
zipalign -f 4 build/base.apk build/aligned.apk

echo "[5/6] sign"
apksigner sign --ks "$KEY" --ks-pass pass:"$PASS" --key-pass pass:"$PASS" \
    --out "dist/$NAME.apk" build/aligned.apk

echo "[6/6] verify"
apksigner verify --print-certs "dist/$NAME.apk" | head -3
aapt dump badging "dist/$NAME.apk" | grep -E "^package|application-label|sdkVersion|targetSdkVersion" | head -5
ls -lh "dist/$NAME.apk"
