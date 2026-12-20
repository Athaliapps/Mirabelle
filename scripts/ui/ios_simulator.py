"""Create a temporary iPhone with a compatible installed runtime."""

import json
import os
import subprocess


def select_device(runtimes, runtime_id=None, device_id=None):
    choices = []
    for runtime in runtimes:
        identifier = runtime["identifier"]
        if not runtime["isAvailable"] or not identifier.startswith("com.apple.CoreSimulator.SimRuntime.iOS-"):
            continue
        if runtime_id and runtime_id != identifier:
            continue
        version = tuple(map(int, runtime["version"].split(".")))
        if version < (18, 2):
            continue
        for device in runtime["supportedDeviceTypes"]:
            if not device["name"].startswith("iPhone"):
                continue
            if device_id and device_id != device["identifier"]:
                continue
            rank = (version, device["name"] == "iPhone 17 Pro")
            choices.append((rank, device["identifier"], identifier))
    if not choices:
        raise ValueError("No compatible iPhone and iOS 18.2 or later runtime found")
    _, device, runtime = max(choices, key=lambda choice: choice[0])
    return device, runtime


if __name__ == "__main__":
    simulators = json.loads(subprocess.check_output(["xcrun", "simctl", "list", "-j", "runtimes"]))
    device, runtime = select_device(
        simulators["runtimes"],
        os.environ.get("MIRABELLE_SIMULATOR_RUNTIME"),
        os.environ.get("MIRABELLE_SIMULATOR_DEVICE_TYPE"),
    )
    subprocess.run(
        ["xcrun", "simctl", "create", f"Mirabelle UI Tests {os.getpid()}", device, runtime],
        check=True,
    )
