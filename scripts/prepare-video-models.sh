#!/bin/sh
# Prepare the native libraries and models at build time.
set -eu

case "${1:-}" in
    android|ios) platform=$1 ;;
    *) echo "Usage: $0 android|ios" >&2; exit 2 ;;
esac

cd "$(dirname "$0")/.."
mkdir -p build/device-video
cd build/device-video
scratch=$(mktemp -d .prepare.XXXXXXXX)
trap 'rm -rf "$scratch"' EXIT

verify() {
    if command -v sha256sum >/dev/null; then
        printf '%s  %s\n' "$2" "$1" | sha256sum -c - >/dev/null
    else
        printf '%s  %s\n' "$2" "$1" | shasum -a 256 -c - >/dev/null
    fi
}

fetch() {
    file=$1
    if [ -f "$file" ] && verify "$file" "$2"; then
        return
    fi
    curl -fsSL --proto '=https' --retry 3 "$3" -o "$scratch/$file"
    verify "$scratch/$file" "$2"
    mv "$scratch/$file" "$file"
}

whisper_sha=7ab15dc88022d2425ad94dcffd8abbf1b6d7018089b4e48d6b40780738e0b445
fetch whisper.tar.gz "$whisper_sha" \
    https://codeload.github.com/ggml-org/whisper.cpp/tar.gz/refs/tags/v1.9.6
source_ready() {
    [ -f "whisper.cpp/.$whisper_sha" ] &&
        [ -f whisper.cpp/CMakeLists.txt ] &&
        [ -f whisper.cpp/include/whisper.h ] &&
        [ -f whisper.cpp/src/whisper.cpp ] &&
        [ -f whisper.cpp/ggml/CMakeLists.txt ]
}

if ! source_ready; then
    mkdir "$scratch/whisper"
    tar -xzf whisper.tar.gz -C "$scratch/whisper" --strip-components=1
    touch "$scratch/whisper/.$whisper_sha"
    # Android and iOS can prepare the same archive at the same time.
    tries=0
    until mkdir .whisper-install 2>/dev/null; do
        tries=$((tries + 1))
        if [ "$tries" -gt 30 ]; then
            echo "Could not lock build/device-video/.whisper-install" >&2
            exit 1
        fi
        sleep 1
    done
    trap 'rmdir .whisper-install; rm -rf "$scratch"' EXIT
    if ! source_ready; then
        if [ -d whisper.cpp ]; then
            mv whisper.cpp "$scratch/previous"
        fi
        mv "$scratch/whisper" whisper.cpp
    fi
    rmdir .whisper-install
    trap 'rm -rf "$scratch"' EXIT
fi

fetch ggml-base-q5_1.bin 422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898 \
    https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin
if [ "$platform" = android ]; then
    tessdata=https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/4.1.0
    fetch eng.traineddata 7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2 "$tessdata/eng.traineddata"
    fetch fra.traineddata ced037562e8c80c13122dece28dd477d399af80911a28791a66a63ac1e3445ca "$tessdata/fra.traineddata"
fi
