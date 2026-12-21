"""Show the results of both UI modes in a GitHub Actions check."""

import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET


def junit_results(paths):
    total = 0
    failures = []
    for path in paths:
        for case in ET.parse(path).iter("testcase"):
            total += 1
            for child in case:
                if child.tag in {"failure", "error", "skipped"}:
                    locations = re.findall(r"Android\w+UiTest\.kt:\d+", child.text or "")
                    source = ", ".join(dict.fromkeys(locations[:3]))
                    suffix = f" ({source})" if source else ""
                    reason = child.get("type") or child.tag
                    failures.append(f"{case.get('name')}{suffix} {reason}")
                    break
    return total - len(failures), total, failures


def xcode_results(mode):
    folder = Path("build/ios-ui-tests")
    bundles = list(folder.glob(f"{mode}-*.xcresult"))
    if not bundles:
        for log in folder.glob(f"{mode}-*.log"):
            errors = build_errors(log)
            if errors:
                return 0, 0, errors
    if len(bundles) != 1:
        return 0, 0, [f"Expected one Xcode result bundle, found {len(bundles)}"]
    summary = json.loads(subprocess.check_output([
        "xcrun", "xcresulttool", "get", "test-results", "summary", "--path", str(bundles[0])
    ]))
    failures = [item["testName"] for item in summary.get("testFailures", [])]
    return summary.get("passedTests", 0), summary.get("totalTestCount", 0), failures


def build_errors(log):
    errors = []
    with log.open(errors="replace") as lines:
        for line in lines:
            if line.startswith("* What went wrong:"):
                errors.extend([next(lines, "").strip(), next(lines, "").strip()])
            elif re.search(r"(^|: )error: |^CMake Error|^curl: |^xcodebuild: error:", line):
                errors.append(line.strip())
            if len(errors) >= 3:
                break
    return [error[:240] for error in errors if error]


def report(label, result):
    passed, total, failures = result
    success = total > 0 and passed == total and not failures
    level = "notice" if success else "error"
    message = f"{passed}/{total} passed" if total else "No test results"
    for failure in failures:
        message += " | " + failure
    escaped = message.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    print(f"::{level} title={label}::{escaped}")
    return success


def report_build_failure(platform):
    if not os.environ.get("RUNNER_TEMP"):
        return
    log = Path(os.environ["RUNNER_TEMP"]) / f"{platform}-ui.log"
    if log.is_file():
        errors = build_errors(log)
        if errors:
            report(f"{platform} build", (0, 0, errors))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("platform", choices=("android", "ios", "web"))
    platform = parser.parse_args().platform
    checks = []
    missing_ui_results = False
    for mode in ("main", "auth"):
        folder = Path("outputs/ui") / platform / mode
        if platform == "ios":
            result = xcode_results(mode)
        elif platform == "android":
            result = junit_results(folder.glob("results/**/TEST-*.xml"))
        else:
            result = junit_results(folder.glob("junit.xml"))
        missing_ui_results |= result[1] == 0
        checks.append(report(f"{platform} UI {mode}", result))
    if platform != "android":
        task = "iosSimulatorArm64Test" if platform == "ios" else "wasmJsBrowserTest"
        for module in ("shared", "composeApp"):
            folder = Path(module) / "build/test-results" / task
            checks.append(report(f"{module} {task}", junit_results(folder.glob("TEST-*.xml"))))
    if missing_ui_results:
        report_build_failure(platform)
    if not all(checks):
        raise SystemExit(1)


if __name__ == "__main__":
    main()
