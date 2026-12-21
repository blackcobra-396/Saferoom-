#!/bin/bash
# Compilation locale sans Gradle : aapt2 + javac + d8 + zipalign + apksigner
set -e
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/.rifq-build/jdk}"
SDK="${ANDROID_SDK:-${ANDROID_HOME:-$HOME/workspace/.rifq-build/android-sdk}}"
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-35/android.jar"
export PATH="$JAVA_HOME/bin:$PATH"
rm -rf build && mkdir -p build/gen build/classes build/dex
"$BT/aapt2" compile --dir app/src/main/res -o build/res.zip
"$BT/aapt2" link -o build/app-unsigned.apk -I "$JAR" \
  --manifest app/src/main/AndroidManifest.xml \
  --java build/gen --min-sdk-version 26 --target-sdk-version 35 build/res.zip
find app/src/main/java build/gen -name "*.java" > build/sources.txt
javac -source 17 -target 17 -cp "$JAR" -d build/classes @build/sources.txt
R8_JAR=""
for c in "$SDK/cmdline-tools/latest/lib/r8.jar" "$SDK/cmdline-tools/lib/r8.jar"; do
  [ -f "$c" ] && R8_JAR="$c" && break
done
[ -z "$R8_JAR" ] && R8_JAR="$(find "$SDK/cmdline-tools" -name r8.jar 2>/dev/null | head -1)"
if [ -n "$R8_JAR" ]; then
  # Release: shrink + optimize + obfuscate (unreadable names)
  java -cp "$R8_JAR" com.android.tools.r8.R8 --release --lib "$JAR" \
    --min-api 26 --pg-conf proguard-rules.pro --output build/dex \
    $(find build/classes -name "*.class")
else
  echo "WARNING: r8.jar not found, building WITHOUT obfuscation" >&2
  "$BT/d8" --lib "$JAR" --min-api 26 --output build/dex \
    $(find build/classes -name "*.class")
fi
cd build && zip -q app-unsigned.apk -j dex/classes.dex && cd ..
"$BT/zipalign" -f 4 build/app-unsigned.apk build/app-aligned.apk
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias debug -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=SafeRoom Debug,O=Reda,C=FR"
fi
mkdir -p "$HOME/workspace/your_files/saferoom"
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --out "$HOME/workspace/your_files/saferoom/saferoom.apk" build/app-aligned.apk
"$BT/apksigner" verify "$HOME/workspace/your_files/saferoom/saferoom.apk"
ls -lh "$HOME/workspace/your_files/saferoom/saferoom.apk"
echo "APK OK"
