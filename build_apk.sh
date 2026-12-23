#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/antigravity/KelimeKilit"
SDK_DIR="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="$SDK_DIR/build-tools/35.0.0"
ANDROID_JAR="$SDK_DIR/platforms/android-35/android.jar"

BUILD_DIR="$PROJECT_DIR/build"
GEN_DIR="$BUILD_DIR/gen"
OBJ_DIR="$BUILD_DIR/obj"
RES_ZIP="$BUILD_DIR/compiled_res.zip"
DEX_DIR="$BUILD_DIR/dex"
KEYSTORE="$PROJECT_DIR/kelimekilit-release.jks"
UNSIGNED_APK="$BUILD_DIR/KelimeKilit-unsigned.apk"
ALIGNED_APK="$BUILD_DIR/KelimeKilit-aligned.apk"
FINAL_APK="$PROJECT_DIR/KelimeKilit.apk"

rm -rf "$BUILD_DIR"
mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR"

echo "[1/6] Compiling resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile \
  --dir "$PROJECT_DIR/app/src/main/res" \
  -o "$RES_ZIP"

echo "[2/6] Linking resources and generating R.java..."
sed 's/<manifest /<manifest package="com.kelimekilit.app" /' \
  "$PROJECT_DIR/app/src/main/AndroidManifest.xml" > "$BUILD_DIR/AndroidManifest.xml"

"$BUILD_TOOLS/aapt2" link \
  -o "$UNSIGNED_APK" \
  -I "$ANDROID_JAR" \
  --manifest "$BUILD_DIR/AndroidManifest.xml" \
  -A "$PROJECT_DIR/app/src/main/assets" \
  --java "$GEN_DIR" \
  --min-sdk-version 24 \
  --target-sdk-version 35 \
  --version-code 3 \
  --version-name "3.0" \
  "$RES_ZIP"

echo "[3/6] Compiling Java sources..."
find "$PROJECT_DIR/app/src/main/java" "$GEN_DIR" -name "*.java" > "$BUILD_DIR/sources.txt"
javac \
  --release 11 \
  -encoding UTF-8 \
  -classpath "$ANDROID_JAR" \
  -d "$OBJ_DIR" \
  @"$BUILD_DIR/sources.txt"

echo "[4/6] Converting class files to DEX with d8..."
CLASS_FILES=$(find "$OBJ_DIR" -name "*.class")
"$BUILD_TOOLS/d8" \
  --min-api 24 \
  --lib "$ANDROID_JAR" \
  --output "$DEX_DIR" \
  $CLASS_FILES

echo "[5/6] Packaging classes.dex into APK and zipaligning..."
python3 - "$UNSIGNED_APK" "$DEX_DIR/classes.dex" <<'PY'
import sys, zipfile
apk_path, dex_path = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk_path, "a", compression=zipfile.ZIP_DEFLATED) as zf:
    zf.write(dex_path, "classes.dex")
PY

"$BUILD_TOOLS/zipalign" -f -p 4 "$UNSIGNED_APK" "$ALIGNED_APK"

echo "[6/6] Signing APK (v1 + v2 + v3)..."
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -alias kelimekilit \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -storepass kelimekilit2026 \
    -keypass kelimekilit2026 \
    -dname "CN=KelimeKilit, OU=Mobile, O=KelimeKilit, L=Istanbul, ST=Istanbul, C=TR"
fi

"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias kelimekilit \
  --ks-pass pass:kelimekilit2026 \
  --key-pass pass:kelimekilit2026 \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --out "$FINAL_APK" \
  "$ALIGNED_APK"

echo "Build complete: $FINAL_APK"
ls -lh "$FINAL_APK"
