#!/bin/sh
set -eu

cd "$(dirname "$0")/../.."

case "${MIRABELLE_UI_MODE:-}" in
    main) mode=main; test_class=com.mirabelle.app.AndroidMainUiTest ;;
    auth) mode=auth; test_class=com.mirabelle.app.AndroidAuthUiTest ;;
    *) echo "Set MIRABELLE_UI_MODE to main or auth" >&2; exit 2 ;;
esac
selected_test=$test_class
if [ -n "${MIRABELLE_UI_TEST_METHOD:-}" ]; then
    case "$MIRABELLE_UI_TEST_METHOD" in
        *[!A-Za-z0-9_]* ) echo "Invalid Android UI test method" >&2; exit 2 ;;
    esac
    selected_test="$test_class#$MIRABELLE_UI_TEST_METHOD"
fi

python3 -B scripts/ui/verify.py android

if ! command -v adb >/dev/null 2>&1; then
    echo "Android platform tools are required" >&2
    exit 2
fi

if [ -n "${ANDROID_SERIAL:-}" ]; then
    serial=$ANDROID_SERIAL
else
    serial=$(adb devices | awk '$2 == "device" && $1 ~ /^emulator-/ { print $1 }')
    count=$(printf '%s\n' "$serial" | awk 'NF { n++ } END { print n+0 }')
    if [ "$count" -ne 1 ]; then
        echo "Start one Android emulator or set ANDROID_SERIAL" >&2
        exit 2
    fi
fi

connected=$(adb devices | awk '$2 == "device" { print $1 }')
if [ "$connected" != "$serial" ]; then
    echo "Only the selected emulator may be connected during Android UI tests" >&2
    exit 2
fi

case "$serial" in
    emulator-*) ;;
    *) echo "Android UI tests only run on an emulator" >&2; exit 2 ;;
esac

if [ "$(adb -s "$serial" shell getprop ro.kernel.qemu | tr -d '\r')" != "1" ]; then
    echo "The selected Android device is not an emulator" >&2
    exit 2
fi

export ANDROID_SERIAL=$serial
rm -rf androidApp/build/outputs/androidTest-results/connected \
    androidApp/build/reports/androidTests/connected \
    androidApp/build/outputs/connected_android_test_additional_output
started=$(date +%s)
artifact_dir="outputs/ui/android/$mode"
rm -rf "$artifact_dir/results" "$artifact_dir/report" "$artifact_dir/screenshots"
copy_artifacts() {
    mkdir -p "$artifact_dir"
    if [ -d androidApp/build/outputs/androidTest-results/connected ]; then
        mkdir -p "$artifact_dir/results"
        cp -R androidApp/build/outputs/androidTest-results/connected/. "$artifact_dir/results/"
    fi
    if [ -d androidApp/build/reports/androidTests/connected ]; then
        mkdir -p "$artifact_dir/report"
        cp -R androidApp/build/reports/androidTests/connected/. "$artifact_dir/report/"
    fi
    if [ "$mode" = main ]; then
        additional_dir="androidApp/build/outputs/connected_android_test_additional_output"
        if [ -d "$additional_dir" ]; then
            mkdir -p "$artifact_dir/screenshots"
            find "$additional_dir" -type f -name '*.png' \
                -path "*/$MIRABELLE_UI_RUN_ID/*" \
                -exec cp '{}' "$artifact_dir/screenshots/" \;
        fi
        remote_dir="/sdcard/Android/data/com.mirabelle.app.development/files/ui-failures/mirabelle-ui/$MIRABELLE_UI_RUN_ID"
        if adb -s "$serial" shell test -d "$remote_dir"; then
            mkdir -p "$artifact_dir/screenshots"
            adb -s "$serial" pull "$remote_dir/." "$artifact_dir/screenshots" >/dev/null || \
                echo "Could not copy Android failure screenshots" >&2
        fi
    fi
}
trap copy_artifacts EXIT
./gradlew :androidApp:connectedDebugAndroidTest \
    -Pmirabelle.android.environment=development \
    "-Pandroid.testInstrumentationRunnerArguments.class=$selected_test" \
    "-Pandroid.testInstrumentationRunnerArguments.mirabelleUiRunId=$MIRABELLE_UI_RUN_ID" \
    --no-daemon

python3 - "$test_class" "$started" "${MIRABELLE_UI_TEST_METHOD:-}" <<'PY'
import glob
import os
import sys
import xml.etree.ElementTree as ET

test_class = sys.argv[1]
started = int(sys.argv[2])
method = sys.argv[3]
count = 0
for path in glob.glob("androidApp/build/outputs/androidTest-results/connected/**/*.xml", recursive=True):
    if os.path.getmtime(path) < started:
        continue
    root = ET.parse(path).getroot()
    for case in root.iter("testcase"):
        if case.attrib.get("classname") == test_class and (
            not method or case.attrib.get("name") == method
        ):
            if any(case.find(tag) is not None for tag in ("skipped", "failure", "error")):
                sys.exit(f"Android UI test did not pass: {test_class}.{case.get('name')}")
            count += 1
if count == 0:
    sys.exit(f"No tests ran for {test_class}")
print(f"Ran {count} Android UI tests in {test_class}")
PY
