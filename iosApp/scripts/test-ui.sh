#!/bin/sh
set -eu

repo=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
cd "$repo"

mode=${MIRABELLE_UI_MODE:?Set MIRABELLE_UI_MODE to main or auth}
base_url=${MIRABELLE_TEST_BASE_URL:?Set MIRABELLE_TEST_BASE_URL to the disposable local server URL}
case "$mode" in
  main) test_class=MirabelleMainUITests ;;
  auth) test_class=MirabelleAuthUITests ;;
  *) echo "Unknown UI test mode: $mode" >&2; exit 2 ;;
esac
test_selection=${MIRABELLE_UI_TEST_FILTER:-MirabelleUITests/$test_class}
if [ "$base_url" != http://127.0.0.1:18081 ]; then
  echo "UI tests require the disposable server at http://127.0.0.1:18081" >&2
  exit 2
fi

python3 -B scripts/ui/verify.py ios

simulator=$(python3 -B scripts/ui/ios_simulator.py)
cleanup() {
  xcrun simctl delete "$simulator" || true
}
trap cleanup EXIT HUP INT TERM
xcrun simctl boot "$simulator"
xcrun simctl bootstatus "$simulator" -b

results="$repo/build/ios-ui-tests"
mkdir -p "$results"
result_bundle="$results/$mode-$(date -u +%Y%m%dT%H%M%SZ)-$$.xcresult"
log="$results/$mode-$(date -u +%Y%m%dT%H%M%SZ)-$$.log"
derived="$results/derived"

JAVA_HOME=${JAVA_HOME:-/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home}
export JAVA_HOME

if xcodebuild \
  -project iosApp/iosApp.xcodeproj \
  -scheme MirabelleUITests \
  -configuration Debug \
  -destination "platform=iOS Simulator,id=$simulator" \
  -derivedDataPath "$derived" \
  -parallel-testing-enabled NO \
  MIRABELLE_ENVIRONMENT=development \
  MIRABELLE_DISPLAY_NAME="Mirabelle UI Tests" \
  MIRABELLE_API_ORIGIN="$base_url" \
  MIRABELLE_LOCAL_NETWORKING=1 \
  MIRABELLE_UI_RUN_ID="$MIRABELLE_UI_RUN_ID" \
  build-for-testing >"$log" 2>&1; then
  :
else
  tail -n 120 "$log" >&2
  exit 1
fi

app_plist="$derived/Build/Products/Debug-iphonesimulator/Mirabelle.app/Info.plist"
share_plist="$derived/Build/Products/Debug-iphonesimulator/Mirabelle.app/PlugIns/Share.appex/Info.plist"
read_plist() { plutil -extract "$2" raw "$1"; }
test "$(read_plist "$app_plist" CFBundleIdentifier)" = com.mirabelle.app.ios.development
test "$(read_plist "$app_plist" MirabelleEnvironment)" = development
test "$(read_plist "$app_plist" MirabelleApiOrigin)" = "$base_url"
test "$(read_plist "$app_plist" MirabelleShareGroup)" = group.com.mirabelle.app.ios.development.share
test "$(read_plist "$share_plist" CFBundleIdentifier)" = com.mirabelle.app.ios.development.share
test "$(read_plist "$share_plist" MirabelleShareGroup)" = group.com.mirabelle.app.ios.development.share

set -- "$derived"/Build/Products/MirabelleUITests_*.xctestrun
if [ "$#" -ne 1 ] || [ ! -f "$1" ]; then
  echo "Expected one Mirabelle UI test run file" >&2
  exit 1
fi
xctestrun=$1

python3 - "$xctestrun" "$MIRABELLE_UI_RUN_ID" <<'PY'
import plistlib
import sys

path, run_id = sys.argv[1:]
with open(path, "rb") as source:
    settings = plistlib.load(source)
settings["MirabelleUITests"]["EnvironmentVariables"]["MIRABELLE_UI_RUN_ID"] = run_id
settings["MirabelleUITests"]["TestingEnvironmentVariables"]["MIRABELLE_UI_RUN_ID"] = run_id
with open(path, "wb") as target:
    plistlib.dump(settings, target)
PY

if [ "$mode" = main ] && [ "${MIRABELLE_UI_RUN_MEDIA:-0}" = 1 ]; then
  iosApp/scripts/test-media.sh "$simulator" "$derived/Build/Intermediates.noindex/iosApp.build/Debug-iphonesimulator/iosApp.build/whisper/lib"
fi

if TEST_RUNNER_MIRABELLE_UI_RUN_ID="$MIRABELLE_UI_RUN_ID" xcodebuild \
  -xctestrun "$xctestrun" \
  -destination "platform=iOS Simulator,id=$simulator" \
  -resultBundlePath "$result_bundle" \
  -parallel-testing-enabled NO \
  -only-testing:"$test_selection" \
  -testLanguage en \
  -testRegion US \
  test-without-building >>"$log" 2>&1; then
  tail -n 35 "$log"
else
  tail -n 120 "$log" >&2
  echo "Xcode test result: $result_bundle" >&2
  exit 1
fi

python3 - "$result_bundle" "$test_class" <<'PY'
import json
import subprocess
import sys

bundle, test_class = sys.argv[1:]
result = subprocess.run(
    ["xcrun", "xcresulttool", "get", "test-results", "summary", "--path", bundle],
    check=True,
    capture_output=True,
    text=True,
)
summary = json.loads(result.stdout)
count = summary.get("totalTestCount", 0)
if count < 1:
    raise SystemExit(f"No {test_class} tests ran")
passed = summary.get("passedTests", 0)
if passed != count or summary.get("skippedTests", 0) or summary.get("failedTests", 0):
    raise SystemExit(f"Only {passed} of {count} {test_class} tests passed")
print(f"{test_class}: {count} tests passed")
PY
