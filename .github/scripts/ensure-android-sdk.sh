#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_HOME:?ANDROID_HOME is required}"
platform_dir="$ANDROID_HOME/platforms/android-34"
tools_dir="$ANDROID_HOME/build-tools/34.0.0"
scope="${1:-platform-and-build-tools}"
missing=()

case "$scope" in
    platform-and-build-tools)
        if ! [[ -s "$platform_dir/android.jar" && -r "$platform_dir/package.xml" ]] ||
            ! grep -Fq 'path="platforms;android-34"' "$platform_dir/package.xml"; then
            missing+=("platforms;android-34")
        fi
        ;;
    build-tools) ;;
    *) printf 'Unknown SDK provisioning scope: %s\n' "$scope" >&2; exit 2 ;;
esac

if ! [[ -x "$tools_dir/aapt2" && -x "$tools_dir/d8" && -x "$tools_dir/apksigner" &&
        -x "$tools_dir/zipalign" && -r "$tools_dir/package.xml" ]] ||
    ! grep -Fq 'path="build-tools;34.0.0"' "$tools_dir/package.xml"; then
    missing+=("build-tools;34.0.0")
fi

if (( ${#missing[@]} )); then
    printf 'Installing missing Android SDK package: %s\n' "${missing[@]}"
    "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "${missing[@]}"
else
    printf 'Pinned Android SDK packages are already installed (%s).\n' "$scope"
fi
