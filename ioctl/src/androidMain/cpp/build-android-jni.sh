#!/usr/bin/env bash
set -euo pipefail

# Builds libioctl_kmp.so for all Android ABIs bundled in the AAR using the
# official Android NDK. Set ANDROID_NDK_HOME (or ANDROID_NDK_ROOT) to the NDK:
#   ./ioctl/src/androidMain/cpp/build-android-jni.sh
cd "$(dirname "$0")"

if [[ -z "${ANDROID_NDK_HOME:-}" ]]; then
    ANDROID_NDK_HOME="${ANDROID_NDK_ROOT:-}"
fi
if [[ -z "${ANDROID_NDK_HOME:-}" ]]; then
    for root in "${ANDROID_SDK_ROOT:-}" "${ANDROID_HOME:-}" "$HOME/Android/Sdk"; do
        if [[ -n "$root" && -d "$root/ndk" ]]; then
            ANDROID_NDK_HOME="$(find "$root/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
            [[ -n "$ANDROID_NDK_HOME" ]] && break
        fi
    done
fi
if [[ -z "${ANDROID_NDK_HOME:-}" || ! -d "$ANDROID_NDK_HOME" ]]; then
    echo "Android NDK not found; set ANDROID_NDK_HOME to an installed NDK." >&2
    exit 1
fi

TOOLCHAIN=""
for host_tag in linux-x86_64 darwin-x86_64 darwin-arm64; do
    candidate="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$host_tag"
    if [[ -x "$candidate/bin/llvm-strip" ]]; then
        TOOLCHAIN="$candidate"
        break
    fi
done
if [[ -z "$TOOLCHAIN" ]]; then
    echo "Unsupported NDK host toolchain under $ANDROID_NDK_HOME" >&2
    exit 1
fi

OUT_DIR="../jniLibs"
API=21
TARGETS=(
    "arm64-v8a:aarch64-linux-android${API}"
    "armeabi-v7a:armv7a-linux-androideabi${API}"
    "x86:i686-linux-android${API}"
    "x86_64:x86_64-linux-android${API}"
)

for entry in "${TARGETS[@]}"; do
    IFS=: read -r abi target <<< "$entry"
    mkdir -p "$OUT_DIR/$abi"
    "$TOOLCHAIN/bin/${target}-clang" \
        -shared -fPIC -O2 -Wall -Wextra \
        ioctl_jni.c \
        -o "$OUT_DIR/$abi/libioctl_kmp.so" \
        -Wl,-soname,libioctl_kmp.so
    "$TOOLCHAIN/bin/llvm-strip" --strip-unneeded "$OUT_DIR/$abi/libioctl_kmp.so"
done
