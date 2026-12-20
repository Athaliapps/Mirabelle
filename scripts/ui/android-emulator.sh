#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/../.."
export PATH="${ANDROID_HOME:?}/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
image=${MIRABELLE_UI_SYSTEM_IMAGE:-system-images;android-35;google_apis;x86_64}
name="mirabelle-ui-$$"
export ANDROID_AVD_HOME
ANDROID_AVD_HOME=$(mktemp -d)
export ANDROID_SERIAL=emulator-5554

cleanup() {
    if [[ -n ${emulator_pid:-} ]]; then
        kill "$emulator_pid" 2>/dev/null || true
        wait "$emulator_pid" || true
    fi
    avdmanager delete avd -n "$name" >/dev/null 2>&1 || true
    rmdir "$ANDROID_AVD_HOME" 2>/dev/null || true
}
trap cleanup EXIT

if adb devices | awk 'NR > 1 && NF { found=1 } END { exit !found }'; then
    echo "Use an isolated runner with no connected Android devices." >&2
    exit 1
fi

device_dir="$ANDROID_AVD_HOME/$name.avd"
echo no | avdmanager create avd -n "$name" -k "$image" -p "$device_dir" \
    --device "${MIRABELLE_UI_DEVICE_PROFILE:-pixel_6}"
python3 - "$device_dir/config.ini" <<'PY'
from pathlib import Path
import sys

config = Path(sys.argv[1])
lines = [line for line in config.read_text().splitlines() if line.split("=")[0].strip() != "hw.keyboard"]
config.write_text("\n".join(lines + ["hw.keyboard=yes", ""]))
PY
mkdir -p outputs/ui/android
emulator -avd "$name" -port 5554 -accel on -no-window -no-audio -no-snapshot \
    -gpu swiftshader_indirect >outputs/ui/android/emulator.log 2>&1 &
emulator_pid=$!
for ((i = 0; i < 180; i++)); do
    if ! kill -0 "$emulator_pid" 2>/dev/null; then
        tail -40 outputs/ui/android/emulator.log >&2
        exit 1
    fi
    if [[ $(adb -s "$ANDROID_SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]]; then
        adb -s "$ANDROID_SERIAL" shell settings put secure show_ime_with_hard_keyboard 0
        for key in window_animation_scale transition_animation_scale animator_duration_scale; do
            adb -s "$ANDROID_SERIAL" shell settings put global "$key" 0
        done
        python3 scripts/ui/run.py android
        exit 0
    fi
    sleep 2
done
echo "Android did not boot within six minutes." >&2
exit 1
