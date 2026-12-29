#!/usr/bin/env bash
set -euo pipefail
if [ -x "$HOME/workspace/jdk/bin/java" ]; then export JAVA_HOME="$HOME/workspace/jdk"; export PATH="$JAVA_HOME/bin:$PATH"; fi
export TMPDIR="$HOME/workspace/.android-scratch"; mkdir -p "$TMPDIR"
PROJ="$(cd "$(dirname "$0")" && pwd)"; AND="$PROJ/android"
SDK="$HOME/workspace/android-sdk"; BT="$SDK/build-tools/34.0.0"; JAR="$SDK/platforms/android-34/android.jar"
OUT="$HOME/workspace/your_files/minimal-launcher"; BUILD="$PROJ/build-android"
rm -rf "$BUILD"; mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$OUT"
"$BT/aapt2" compile --dir "$AND/res" -o "$BUILD/res.zip"
"$BT/aapt2" link -o "$BUILD/unsigned.apk" -I "$JAR" --manifest "$AND/AndroidManifest.xml" --java "$BUILD/gen" --min-sdk-version 26 --target-sdk-version 34 --version-code 3 --version-name 1.2 "$BUILD/res.zip"
find "$AND/src" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" -d "$BUILD/classes" @"$BUILD/sources.txt"
"$BT/d8" --lib "$JAR" --min-api 26 --output "$BUILD/dex" "$BUILD"/classes/com/minimal/launcher/*.class
(cd "$BUILD/dex" && zip -q "$BUILD/unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
KEYSTORE="$AND/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then keytool -genkeypair -v -keystore "$KEYSTORE" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"; fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android --out "$OUT/MinimalLauncher.apk" "$BUILD/aligned.apk"
"$BT/apksigner" verify --verbose --print-certs "$OUT/MinimalLauncher.apk"
"$BT/zipalign" -c -p 4 "$OUT/MinimalLauncher.apk" && echo "zipalign OK"
"$BT/aapt2" dump badging "$OUT/MinimalLauncher.apk"
"$BT/aapt2" dump xmltree "$OUT/MinimalLauncher.apk" --file AndroidManifest.xml | grep -A2 -i "HOME\|LAUNCHER\|DEFAULT" | head -40
ls -lh "$OUT/MinimalLauncher.apk"; sha256sum "$OUT/MinimalLauncher.apk"
