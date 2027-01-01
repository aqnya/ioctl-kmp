#!/usr/bin/env bash
set -euo pipefail

# Builds libioctl_kmp.so for all Android ABIs bundled in the AAR.
# On Termux, install `ndk-multilib` first so the non-aarch64 sysroots exist.
cd "$(dirname "$0")"

JAVA_HOME="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")") }"
JAVA_HOME="${JAVA_HOME% }"
JNI_INCLUDE="$JAVA_HOME/include"
JNI_LINUX_INCLUDE="$JAVA_HOME/include/linux"
PREFIX="${PREFIX:-/usr}"

CC="${CC:-clang}"
OUT_DIR="../jniLibs"
TARGETS=(
    "arm64-v8a:aarch64-linux-android21:aarch64-linux-android"
    "armeabi-v7a:armv7a-linux-androideabi21:arm-linux-androideabi"
    "x86:i686-linux-android21:i686-linux-android"
    "x86_64:x86_64-linux-android21:x86_64-linux-android"
)

for entry in "${TARGETS[@]}"; do
    IFS=: read -r abi triple libdir <<< "$entry"
    mkdir -p "$OUT_DIR/$abi"
    extra_flags=()
    if [[ -d "$PREFIX/opt/ndk-multilib/$libdir/lib" ]]; then
        extra_flags+=("-L$PREFIX/opt/ndk-multilib/$libdir/lib")
    fi
    "$CC" \
        "--target=$triple" \
        -shared -fPIC -O2 -Wall -Wextra \
        -I"$JNI_INCLUDE" -I"$JNI_LINUX_INCLUDE" \
        "${extra_flags[@]}" \
        ioctl_jni.c \
        -o "$OUT_DIR/$abi/libioctl_kmp.so" \
        -Wl,-soname,libioctl_kmp.so
    if command -v llvm-strip >/dev/null 2>&1; then
        llvm-strip --strip-unneeded "$OUT_DIR/$abi/libioctl_kmp.so"
    fi
    if command -v patchelf >/dev/null 2>&1; then
        patchelf --remove-rpath "$OUT_DIR/$abi/libioctl_kmp.so"
    fi
    if command -v llvm-objcopy >/dev/null 2>&1; then
        llvm-objcopy \
            --remove-section .note.android.ident \
            --remove-section .comment \
            "$OUT_DIR/$abi/libioctl_kmp.so"
    fi
done
