#!/bin/sh
set -eu

repo=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
cd "$repo"

results="$repo/build/ios-ui-tests"
mkdir -p "$results"
derived="$results/derived"
log="$results/build.log"

JAVA_HOME=${JAVA_HOME:-/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home}
export JAVA_HOME

if xcodebuild \
  -project iosApp/iosApp.xcodeproj \
  -scheme MirabelleUITests \
  -configuration Debug \
  -destination "generic/platform=iOS Simulator" \
  -derivedDataPath "$derived" \
  -parallel-testing-enabled NO \
  MIRABELLE_ENVIRONMENT=development \
  MIRABELLE_DISPLAY_NAME="Mirabelle UI Tests" \
  MIRABELLE_API_ORIGIN=http://127.0.0.1:18081 \
  MIRABELLE_LOCAL_NETWORKING=1 \
  ARCHS=arm64 COMPILER_INDEX_STORE_ENABLE=NO \
  build-for-testing >"$log" 2>&1; then
  :
else
  tail -n 120 "$log" >&2
  exit 1
fi
