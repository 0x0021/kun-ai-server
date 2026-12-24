#!/bin/bash
# 编译管理端 APK：优先使用项目内便携工具链，否则回退到系统 JAVA_HOME / ANDROID_HOME / gradle
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
if [ -d "$ROOT/.toolchain/android-sdk" ]; then
  export JAVA_HOME="$ROOT/.toolchain/openjdk@17/17.0.21.1/libexec/openjdk.jdk/Contents/Home"
  export ANDROID_HOME="$ROOT/.toolchain/android-sdk"
  export ANDROID_SDK_ROOT="$ANDROID_HOME"
  export PATH="$ANDROID_HOME/platform-tools:$JAVA_HOME/bin:$PATH"
  GRADLE="$ROOT/.toolchain/gradle@8/8.14.9/libexec/bin/gradle"
else
  GRADLE="${GRADLE:-gradle}"
  : "${ANDROID_HOME:?请设置 ANDROID_HOME 或放置 .toolchain/android-sdk}"
  export ANDROID_SDK_ROOT="$ANDROID_HOME"
fi
cd "$ROOT/android-app"
"$GRADLE" assembleDebug "$@"
echo "APK: $ROOT/android-app/app/build/outputs/apk/debug/app-debug.apk"
