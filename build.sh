#!/data/data/com.termux/files/usr/bin/bash
# Usage: bash build.sh debug | release | install
set -e
cd "$(dirname "$0")"
. ./env.sh
MODE="${1:-debug}"
OUT_DIR="$HOME/storage/downloads"
[ -d "$OUT_DIR" ] || OUT_DIR="$PWD/dist"
mkdir -p "$OUT_DIR"

case "$MODE" in
  debug|install)
    ./gradlew assembleDebug --no-daemon --stacktrace
    APK="app/build/outputs/apk/debug/app-debug.apk"
    cp "$APK" "$OUT_DIR/HimuAI-debug.apk"
    echo "✅ Debug APK: $PWD/$APK"
    echo "✅ কপি: $OUT_DIR/HimuAI-debug.apk"
    [ "$MODE" = "install" ] && termux-open "$OUT_DIR/HimuAI-debug.apk"
    ;;
  release)
    ./gradlew assembleRelease --no-daemon --stacktrace
    UNSIGNED="app/build/outputs/apk/release/app-release-unsigned.apk"
    KS="$HOME/himu-release.jks"
    if [ ! -f "$KS" ]; then
      echo "▶ রিলিজ keystore তৈরি হচ্ছে ($KS) — পাসওয়ার্ড মনে রেখো, হারালে আপডেট দেওয়া যাবে না!"
      keytool -genkeypair -v -keystore "$KS" -alias himu -keyalg RSA -keysize 2048 -validity 10000
    fi
    apksigner sign --ks "$KS" --ks-key-alias himu --out "$OUT_DIR/HimuAI-release.apk" "$UNSIGNED"
    apksigner verify "$OUT_DIR/HimuAI-release.apk" && echo "✅ Release APK: $OUT_DIR/HimuAI-release.apk"
    ;;
  *) echo "Usage: bash build.sh debug|release|install"; exit 1;;
esac
