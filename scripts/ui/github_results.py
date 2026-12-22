"""Show the results of both UI modes in a GitHub Actions check."""

import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET

IOS_RESULTS = Path("build/ios-ui-tests")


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


IOS_ASSERTIONS = re.compile(
    r"^(?:XCTAssertTrue failed - |failed - )?("
    r"(?:Control|Form field) remains hidden"
    r"(?:: (?:recipe|wine|drink|cocktail|dinner|nav|settings|unit)-[a-z0-9-]{1,48}"
    r"(?:, frame: \(-?[0-9.]+, -?[0-9.]+, [0-9.]+, [0-9.]+\))?)?"
    r"|(?:Missing (?:control|field)|Keyboard did not open for|Text did not reach)"
    r"(?::? (?:recipe|wine|drink|cocktail|dinner|nav|settings|unit)-[a-z0-9-]{1,48})?"
    r"|Missing text(?: after scrolling)?|Missing shopping item"
    r"|Import control is hidden|Archive picker did not (?:open|close)"
    r"|Failed to synthesize event: Neither element nor any descendant has keyboard focus)"
    r"(?=$|[:. ,])"
)


def xcode_source_location(nodes, test_name):
    for node in nodes:
        location = xcode_source_location(node.get("children", []), test_name)
        if location:
            return location
        if node.get("name", "").endswith(f".{test_name}") or node.get("nodeType") == "Test Case Run":
            source = node.get("sourceLocation", {})
            file = Path(source.get("filePath", "")).name
            line = source.get("lineNumber")
            if file == "MirabelleUITests.swift" and isinstance(line, int) and line > 0:
                return f"{file}:{line}"
    return ""


def xcode_failure(item, bundle, mode):
    name = item["testName"]
    test_id = item.get("testIdentifierString")
    if test_id:
        try:
            details = json.loads(subprocess.check_output([
                "xcrun", "xcresulttool", "get", "test-results", "test-details",
                "--path", str(bundle), "--test-id", test_id,
            ], stderr=subprocess.DEVNULL, timeout=15))
            source = xcode_source_location(details.get("testRuns", []), name)
            if source:
                name = f"{name} ({source})"
        except (subprocess.SubprocessError, json.JSONDecodeError):
            pass
    if mode == "main":
        first_line = item.get("failureText", "")[:240].partition("\n")[0].rstrip()
        match = IOS_ASSERTIONS.match(first_line)
        if match:
            return f"{name}: {match[1][:144]}"
    return name


def xcode_results(mode):
    folder = IOS_RESULTS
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
    failures = [xcode_failure(item, bundles[0], mode) for item in summary.get("testFailures", [])]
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
    logs = [IOS_RESULTS / "build.log"] if platform == "ios" else []
    if os.environ.get("RUNNER_TEMP"):
        logs.append(Path(os.environ["RUNNER_TEMP"]) / f"{platform}-ui.log")
    for log in logs:
        if log.is_file():
            errors = build_errors(log)
            if errors:
                report(f"{platform} build", (0, 0, errors))
                return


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
