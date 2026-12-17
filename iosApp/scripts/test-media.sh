#!/bin/sh
# Run after the Debug simulator build. Supply a running simulator ID.
set -eu
cd "$(dirname "$0")/../.."
simulator="${1:?Supply the ID of a running iPhone simulator}"
lib="${2:-build/ios-derived/Build/Intermediates.noindex/iosApp.build/Debug-iphonesimulator/iosApp.build/whisper/lib}"
test_dir="$PWD/build/ios-tests"
video="$PWD/build/device-video"
mkdir -p "$test_dir"
magick -size 960x540 xc:white -font composeApp/src/commonMain/composeResources/font/dm_sans_semibold.ttf -pointsize 70 -gravity center \
    -annotate +0+0 '100 g sugar' "$test_dir/frame.png"
ffmpeg -v error -y -loop 1 -framerate 5 -i "$test_dir/frame.png" -i "$video/whisper.cpp/samples/jfk.wav" \
    -c:v libx264 -threads 1 -pix_fmt yuv420p -c:a aac -t 11 "$test_dir/speech.mov"
xcrun --sdk iphonesimulator swiftc -target arm64-apple-ios18.2-simulator \
    -module-cache-path "$test_dir/modules" -I "$video/whisper.cpp/include" -I "$video/whisper.cpp/ggml/include" \
    -import-objc-header iosApp/iosApp/Video/WhisperBridge.h -L "$lib" \
    -lwhisper -lggml -lggml-base -lggml-cpu -lc++ -framework Accelerate \
    iosApp/ShareCore/*.swift iosApp/iosApp/Video/MovieWriter.swift iosApp/iosApp/Video/SpeechDecoder.swift iosApp/iosApp/Video/VideoAnalyzer.swift \
    iosApp/ShareExtension/ShareRequest.swift iosApp/tests/MediaTests.swift -o "$test_dir/media-tests"
xcrun simctl spawn "$simulator" "$test_dir/media-tests" "$video/ggml-base-q5_1.bin" "$test_dir/speech.mov"
