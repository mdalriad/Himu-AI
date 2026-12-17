# HIMU AI (Yesmin) – Android, Kotlin + Compose + Gemini

## Termux-এ বিল্ড (ধাপে ধাপে)

```bash
# 1) ZIP আনপ্যাক (ZIP ফাইলটি Download ফোল্ডারে থাকলে)
pkg install -y unzip
termux-setup-storage
cd ~ && unzip ~/storage/downloads/HimuAI.zip && cd HimuAI

# 2) এক-বারের সেটআপ (JDK 17, Gradle, aapt2, apksigner, SDK লাইসেন্স, wrapper)
bash setup-termux.sh

# 3) Debug APK বিল্ড
bash build.sh debug          # প্রথমবার ১০–৩০ মিনিট লাগতে পারে

# 4) APK কোথায়?
#   app/build/outputs/apk/debug/app-debug.apk
#   ~/storage/downloads/HimuAI-debug.apk

# 5) ইনস্টল
bash build.sh install        # বা ফাইল ম্যানেজার থেকে APK ট্যাপ করো ("অজানা উৎস" অনুমতি লাগবে)

# 6) Release APK (signed)
bash build.sh release
```

## সমস্যা হলে
- `Out of memory` / killed: `gradle.properties`-এ `-Xmx1536m` কমিয়ে `-Xmx1024m` করো, অন্য অ্যাপ বন্ধ করো।
- `aapt2` এরর: `pkg upgrade aapt2`; না হলে `~/.gradle/gradle.properties`-এর override লাইনটি ঠিক পথে আছে কি না দেখো।
- SDK platform ডাউনলোড ব্যর্থ: লাইসেন্স ফাইল `~/android-sdk/licenses/` আছে কি না দেখো এবং ইন্টারনেট চেক করো।
- ভার্সন কনফিগ: AGP 8.7.3 · Gradle 8.9 · Kotlin 2.0.21 · KSP 2.0.21-1.0.28 · compileSdk 35 · minSdk 26.

## প্রথম ব্যবহার
অ্যাপ খুলে Settings → Gemini API key বসাও (https://aistudio.google.com/apikey) → টেস্ট → মডেল বেছে নাও।

## সীমাবদ্ধতা (সৎ তালিকা)
- YouTube: শুধু সার্চ/ওপেন; প্লেব্যাক কন্ট্রোল নেই।
- ওয়েব সার্চ ও ডকুমেন্ট বিশ্লেষণ এই সংস্করণে নেই।
- রিমাইন্ডার inexact alarm; ব্যাটারি অপ্টিমাইজেশনে দেরি হতে পারে, রিবুটে হারায়।
- স্পিচ রিকগনিশন একবারে একটি ভাষায় (Settings-এর ভাষা অনুযায়ী)।
- মেয়েলি TTS ভয়েস শুধু ইঞ্জিন সমর্থন করলে বাছাই হয়।
- APK-এর ভেতরের API key পুরোপুরি সুরক্ষিত নয় → প্রোডাকশনে backend proxy।
