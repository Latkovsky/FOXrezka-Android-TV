#!/usr/bin/env bash
set -euo pipefail

[ -f "$HOME/.cargo/env" ] && . "$HOME/.cargo/env"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export PATH="$ANDROID_HOME/platform-tools:$PATH"

if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/jlink" ]; then
    for candidate in /usr/lib/jvm/java-17-openjdk-amd64 /usr/lib/jvm/java-17-openjdk /usr/lib/jvm/default-java; do
        if [ -x "$candidate/bin/jlink" ]; then
            export JAVA_HOME="$candidate"
            break
        fi
    done
fi

ROOT="$(cd "$(dirname "$0")" && pwd)"
if [ ! -f "$ROOT/android/local.properties" ]; then
    printf 'sdk.dir=%s\n' "$ANDROID_HOME" > "$ROOT/android/local.properties"
fi
GRADLE_BIN="$ROOT/android/gradlew"
if [ ! -x "$GRADLE_BIN" ]; then
    GRADLE_BIN="$HOME/gradle/gradle-8.9/bin/gradle"
fi

echo "==> Сборка Rust-ядра (host, для генерации биндингов)"
cd "$ROOT/core"
cargo build --release

echo "==> Генерация Kotlin-биндингов"
cargo run --release --bin uniffi-bindgen -- generate \
    --library target/release/librezka_core.so \
    --language kotlin \
    --out-dir "$ROOT/android/app/src/main/java"

echo "==> Подготовка Rust-таргетов"
if command -v rustup >/dev/null 2>&1; then
    for target in armv7-linux-androideabi aarch64-linux-android i686-linux-android x86_64-linux-android; do
        if ! rustup target list --installed | grep -qx "$target"; then
            rustup target add "$target"
        fi
    done
fi

echo "==> Кросс-компиляция под Android TV (armeabi-v7a, arm64-v8a, x86, x86_64)"
cargo ndk -t armeabi-v7a -t arm64-v8a -t x86 -t x86_64 \
    -o "$ROOT/android/app/src/main/jniLibs" \
    build --release

echo "==> Сборка APK"
cd "$ROOT/android"
"$GRADLE_BIN" assembleDebug

APK="$ROOT/android/app/build/outputs/apk/debug/app-debug.apk"
echo "==> APK: $APK"

if [ -n "${ADB_SERIAL:-}" ]; then
    echo "==> Установка на устройство $ADB_SERIAL"
    adb -s "$ADB_SERIAL" install -r "$APK"
else
    echo "==> Установка на ТВ/эмулятор:"
    echo "    adb -s <серийный_номер> install -r \"$APK\""
    echo "    (или задайте ADB_SERIAL=192.168.x.x:5555 ./build.sh для автоустановки)"
fi
