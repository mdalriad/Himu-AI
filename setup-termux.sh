#!/data/data/com.termux/files/usr/bin/bash
# One-time setup. Run inside the HimuAI folder:  bash setup-termux.sh
set -e
cd "$(dirname "$0")"

echo "▶ [1/5] প্যাকেজ ইনস্টল হচ্ছে…"
pkg update -y
pkg install -y openjdk-21 gradle aapt aapt2 apksigner unzip curl wget git

. ./env.sh
java -version

echo "▶ [2/5] Android SDK ফোল্ডার ও লাইসেন্স…"
mkdir -p "$ANDROID_HOME/licenses"
printf "\n8933bad161af4178b1185d1a37fbf41ea5269c55\nd56f5187479451eabf01fb78af6dfcb131a6481e\n24333f8a63b6825ea9c5514f83c2829b004d1fee\n" > "$ANDROID_HOME/licenses/android-sdk-license"
printf "\n84831b9409646a918e30573bab4c9c91346d8abd\n" > "$ANDROID_HOME/licenses/android-sdk-preview-license"
echo "sdk.dir=$ANDROID_HOME" > local.properties

echo "▶ [3/5] Termux-এর নিজস্ব aapt2 ব্যবহারের কনফিগ…"
mkdir -p "$HOME/.gradle"
grep -q "aapt2FromMavenOverride" "$HOME/.gradle/gradle.properties" 2>/dev/null || \
  echo "android.aapt2FromMavenOverride=$PREFIX/bin/aapt2" >> "$HOME/.gradle/gradle.properties"

echo "▶ [4/5] Gradle Wrapper (8.9) তৈরি হচ্ছে…"
if [ ! -f gradlew ]; then
  TMP="$(mktemp -d)"
  (cd "$TMP" && gradle wrapper --gradle-version 8.9 --no-daemon)
  cp "$TMP/gradlew" "$TMP/gradlew.bat" .
  mkdir -p gradle && cp -r "$TMP/gradle/wrapper" gradle/
  chmod +x gradlew
  rm -rf "$TMP"
fi

echo "▶ [5/5] স্টোরেজ অনুমতি (APK কপির জন্য)…"
[ -d "$HOME/storage" ] || termux-setup-storage || true

echo "✅ সেটআপ শেষ। এবার:  bash build.sh debug"
