#!/bin/sh
set -eu
cd "$SRCROOT/.."
scripts/prepare-video-models.sh ios
source_dir="$PWD/build/device-video"
build_dir="$TARGET_TEMP_DIR/whisper"
PATH="$PATH:/opt/homebrew/bin:/usr/local/bin"
cmake="${CMAKE_BIN:-$(command -v cmake || true)}"
if [ -z "$cmake" ]; then
    cmake="$HOME/Library/Android/sdk/cmake/4.1.2/bin/cmake"
fi
[ -x "$cmake" ] || { echo "error: Install CMake or set CMAKE_BIN in Local.xcconfig"; exit 1; }

cc=$(xcrun --sdk "$SDKROOT" --find clang)
cxx=$(xcrun --sdk "$SDKROOT" --find clang++)
[ -x "$cc" ] && [ -x "$cxx" ] || { echo "error: Missing Xcode compilers for $SDKROOT"; exit 1; }
if [ -x "$(dirname "$cmake")/ninja" ]; then
    set -- -G Ninja "-DCMAKE_MAKE_PROGRAM=$(dirname "$cmake")/ninja"
else
    set -- -G "Unix Makefiles"
fi
"$cmake" -S "$source_dir/whisper.cpp" -B "$build_dir" "$@" \
    -DCMAKE_C_COMPILER="$cc" -DCMAKE_CXX_COMPILER="$cxx" \
    -DCMAKE_SYSTEM_NAME=iOS -DCMAKE_OSX_SYSROOT="$SDKROOT" -DCMAKE_OSX_ARCHITECTURES=arm64 \
    -DCMAKE_OSX_DEPLOYMENT_TARGET="$IPHONEOS_DEPLOYMENT_TARGET" -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_ARCHIVE_OUTPUT_DIRECTORY="$build_dir/lib" -DBUILD_SHARED_LIBS=OFF \
    -DWHISPER_BUILD_TESTS=OFF -DWHISPER_BUILD_EXAMPLES=OFF -DWHISPER_BUILD_SERVER=OFF \
    -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DGGML_METAL=OFF -DGGML_ACCELERATE=ON -DGGML_BLAS=OFF
"$cmake" --build "$build_dir" --target whisper --parallel 3
resources="$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH"
mkdir -p "$resources"
cp "$source_dir/ggml-base-q5_1.bin" "$resources/"
