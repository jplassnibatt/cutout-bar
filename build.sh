#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
[ -x "$HOME/Android/jdk/bin/javac" ] && export PATH="$HOME/Android/jdk/bin:$PATH"
BT="$SDK/build-tools/36.0.0"
PLATFORM="$SDK/platforms/android-36/android.jar"
rm -rf build && mkdir -p build/gen build/classes build/dex

# --- version from git tag (auto) ---
if git describe --tags --abbrev=0 >/dev/null 2>&1; then
  RELEASE_TAG=$(git describe --tags --abbrev=0)        # v1.0 (kept for filename)
  VERSION_NAME=$(git describe --tags --abbrev=0 | sed 's/^v//')  # 1.0 (manifest only)
  VERSION_CODE=$(git rev-list --count HEAD)
else
  RELEASE_TAG=v1.0
  VERSION_NAME=1.0
  VERSION_CODE=1
fi
cp AndroidManifest.xml build/AndroidManifest.xml
sed -i "s/android:versionCode=\"[0-9]*\"/android:versionCode=\"$VERSION_CODE\"/; s/android:versionName=\"[^\"]*\"/android:versionName=\"$VERSION_NAME\"/" build/AndroidManifest.xml
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$PLATFORM" --manifest build/AndroidManifest.xml --java build/gen --min-sdk-version 31 --target-sdk-version 36 build/res.zip
javac --release 11 -cp "$PLATFORM" -d build/classes $(find src build/gen -name '*.java')
"$BT/d8" --release --lib "$PLATFORM" --min-api 31 --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q -j ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
KS="$HOME/.android/cutoutbar-debug.keystore"
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -alias debug -storepass android -keypass android -dname "CN=Cutout Bar Debug" -keyalg RSA -keysize 2048 -validity 10000
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --out build/cutoutbar.apk build/aligned.apk
"$BT/apksigner" verify build/cutoutbar.apk
cp build/cutoutbar.apk "build/cutoutbar-${RELEASE_TAG}.apk"
echo "built build/cutoutbar-${VERSION_NAME}.apk"
