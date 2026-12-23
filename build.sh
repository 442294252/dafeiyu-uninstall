#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

JAVAC="${JAVAC:-/usr/lib/jvm/java-21-openjdk-arm64/bin/javac}"
KEYTOOL="${KEYTOOL:-/usr/lib/jvm/java-21-openjdk-arm64/bin/keytool}"
KEYSTORE="${KEYSTORE:-keepuninstall.keystore}"
KEY_ALIAS="${KEY_ALIAS:-deiyu}"
OUT="dafeiyu-1.6.apk"
SHIZUKU_CP="tools/shizuku/api/classes.jar:tools/shizuku/provider/classes.jar:tools/shizuku/aidl/classes.jar:tools/shizuku/shared/classes.jar:tools/shizuku/annotation-1.3.0.jar"

rm -rf build
mkdir -p build/gen build/classes build/dex

aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I tools/android.jar
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -Xlint:-options \
  -bootclasspath tools/android.jar -classpath "$SHIZUKU_CP" -d build/classes \
  build/gen/com/deiyu/ahri/R.java src/com/deiyu/ahri/*.java
java -cp tools/r8.jar com.android.tools.r8.D8 --lib tools/android.jar \
  --min-api 24 --output build/dex build/classes/com/deiyu/ahri/*.class $SHIZUKU_CP

aapt package -f -M AndroidManifest.xml -S res -I tools/android.jar -F build/base.apk
cp build/dex/classes.dex build/classes.dex
(cd build && aapt add base.apk classes.dex)
zipalign -f -p 4 build/base.apk build/aligned.apk

: "${KEYSTORE_PASS:?Set KEYSTORE_PASS to the keystore password}"
: "${KEY_PASS:=$KEYSTORE_PASS}"

if [ ! -f "$KEYSTORE" ]; then
  "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" -alias "$KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass:env KEYSTORE_PASS -keypass:env KEY_PASS \
    -dname "CN=daFeiYu, O=deiyu, C=CN"
fi

apksigner sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
  --ks-pass env:KEYSTORE_PASS --key-pass env:KEY_PASS \
  --out "$OUT" build/aligned.apk
apksigner verify --print-certs "$OUT"
echo "Built: $OUT"
