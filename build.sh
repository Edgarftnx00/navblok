#!/usr/bin/env bash
# Compila NavShield Pro sin Gradle: aapt2 + javac + d8 + zipalign + apksigner
set -euo pipefail
cd "$(dirname "$0")"

TOOLS="$HOME/workspace/android-tools"
export JAVA_HOME="$TOOLS/jdk"
BT="$TOOLS/sdk/build-tools/34.0.0"
ANDROID_JAR="$TOOLS/sdk/platforms/android-34/android.jar"
export PATH="$JAVA_HOME/bin:$PATH"

rm -rf build
mkdir -p build/compiled build/classes build/dex build/gen

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir res -o build/compiled/res.zip

echo "== aapt2 link =="
"$BT/aapt2" link \
  -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  -A assets \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  --version-code 44 \
  --version-name 4.3 \
  --java build/gen \
  build/compiled/res.zip

echo "== javac =="
find src build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" \
  -d build/classes @build/sources.txt

echo "== d8 =="
"$BT/d8" --release --min-api 26 --lib "$ANDROID_JAR" \
  --output build/dex $(find build/classes -name '*.class')

echo "== empaquetar dex =="
cd build/dex && zip -q ../unsigned.apk classes.dex && cd ../..

echo "== zipalign =="
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk

echo "== keystore fuera del proyecto =="
# La llave de firma NUNCA vive en el árbol/repo: quien la tenga puede
# firmar actualizaciones como si fuera Edgar. Ruta y contraseña fuera
# del proyecto, con permisos 600.
KEYSTORE="${NAVSHIELD_KEYSTORE:-$HOME/.config/navshield-pro/debug.keystore}"
KS_PASS_FILE="${NAVSHIELD_KS_PASS_FILE:-$HOME/.config/navshield-pro/keystore.pass}"
if [ ! -f "$KEYSTORE" ] || [ ! -f "$KS_PASS_FILE" ]; then
  echo "Falta la llave de firma fuera del proyecto: $KEYSTORE" >&2
  echo "No se genera una nueva: cambiaría la firma y no instalaría encima." >&2
  exit 1
fi
KS_PASS="$(cat "$KS_PASS_FILE")"

echo "== firmar =="
OUT_DIR="${NAVSHIELD_OUT_DIR:-$HOME/workspace/your_files}"
mkdir -p "$OUT_DIR"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KS_PASS" \
  --ks-key-alias egxdebug --key-pass "pass:$KS_PASS" \
  --out "$OUT_DIR/NavShieldPro.apk" build/aligned.apk

echo "== verificar =="
"$BT/apksigner" verify --verbose "$OUT_DIR/NavShieldPro.apk"
"$BT/aapt2" dump badging "$OUT_DIR/NavShieldPro.apk" | head -8 || true
rm -f "$OUT_DIR/NavShieldPro.zip"
(cd "$OUT_DIR" && zip -q NavShieldPro.zip NavShieldPro.apk)
ls -lh "$OUT_DIR/NavShieldPro.apk" "$OUT_DIR/NavShieldPro.zip"
echo "OK"
