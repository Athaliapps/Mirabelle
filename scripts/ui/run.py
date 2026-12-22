#!/usr/bin/env python3
"""Run the Mirabelle UI suites against a new local server for each mode."""

import argparse
import base64
import http.client
import json
import os
from pathlib import Path
import secrets
import shutil
import signal
import socket
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "server/build/libs/mirabelle-server.jar"
WEB = ROOT / "composeApp/build/dist/wasmJs/productionExecutable"
HOST = "127.0.0.1"
PORTS = {"android": 8081, "ios": 18081, "web": 18080}
COMMANDS = {
    "android": ["androidApp/scripts/test-ui.sh"],
    "ios": ["iosApp/scripts/test-ui.sh"],
    "web": ["npm", "test", "--prefix", "scripts/ui/web"],
}
USER = "ui-tester"
PASSWORD = "Mirabelle-ui-test-42"


def request(port, path, mode, payload=None):
    connection = http.client.HTTPConnection(HOST, port, timeout=10)
    headers = {"Content-Type": "application/json"}
    if mode == "auth":
        token = base64.b64encode(f"{USER}:{PASSWORD}".encode()).decode()
        headers["Authorization"] = "Basic " + token
    try:
        body = json.dumps(payload) if payload is not None else None
        connection.request("POST" if body else "GET", path, body, headers)
        response = connection.getresponse()
        data = response.read()
        if response.status >= 300:
            raise RuntimeError(f"{path} returned {response.status}: {data[:200]!r}")
        return data
    finally:
        connection.close()


def seed(port, mode):
    def create(resource, **values):
        return json.loads(request(port, "/api/" + resource, mode, values))

    def recipe(name, ingredient, first, second):
        return create(
            "recipes", name=name, time=15, servings=2,
            ingredients=[{"name": ingredient, "qty": 100, "unit": "g"}],
            steps=[{"text": first}, {"text": second}],
        )

    rice = recipe("Lemon Rice", "rice", "Rinse the rice.", "Cook the rice.")
    recipe("Carrot Soup", "carrot", "Dice the carrot.", "Simmer until soft.")
    create(
        "wines", name="Ruby Hill", producer="La Rive", region="Bordeaux",
        country="France", type="red", vintage="2020", rating=4, color="#7a1818",
        organo=dict(acidity=2, tannin=3, body=4, fruit=2, finish=3),
        nose="Black cherry", palate="Plum", pairings="Stew", notes="Oak",
    )
    create(
        "drinks", name="Juniper Gin", category="gin", producer="North Mill",
        origin="England", abv=40, notes="Citrus", pairings="Tonic",
    )
    create(
        "cocktails", name="Lime Fizz",
        ingredients=[{"name": "lime juice", "qty": 30, "unit": "ml"}],
        steps=[{"text": "Stir over ice."}],
    )
    create("dinners", name="Sunday Supper", servings=2, courses=[{"recipeId": rice["id"]}])


def wait_for_server(process, port, mode, marker):
    for _ in range(120):
        if process.poll() is not None:
            raise RuntimeError(f"Test server exited with status {process.returncode}")
        try:
            if request(port, "/ui-run.txt", mode) != marker:
                raise RuntimeError("The server belongs to another run")
            if json.loads(request(port, "/ready", mode))["status"] == "ready":
                return
        except (ConnectionRefusedError, ConnectionResetError):
            pass
        time.sleep(0.5)
    raise RuntimeError("The test server did not become ready")


def server_environment(folder, port, mode):
    env = {k: v for k, v in os.environ.items() if not k.startswith("MIRABELLE_")}
    env.update(
        PORT=str(port),
        MIRABELLE_BIND_HOST=HOST,
        MIRABELLE_DB_PATH=str(folder / "test.db"),
        MIRABELLE_IMAGE_ROOT=str(folder / "images"),
        MIRABELLE_WEB_ROOT=str(folder / "static"),
        MIRABELLE_PUBLIC_BASE_URL=f"http://{HOST}:{port}",
        MIRABELLE_AUTH_MODE="basic" if mode == "auth" else "disabled",
        MIRABELLE_AUTH_ALLOW_DISABLED="true" if mode == "main" else "false",
        MIRABELLE_BASIC_USERNAME=USER,
        MIRABELLE_BASIC_PASSWORD=PASSWORD,
        MIRABELLE_AUTH_SESSION_SECRET=secrets.token_urlsafe(36),
    )
    return env


def run(platform, mode, folder, serve):
    port = PORTS[platform]
    origin = f"http://{HOST}:{port}"
    if os.environ.get("MIRABELLE_TEST_BASE_URL", origin) != origin:
        raise ValueError(f"{platform} UI tests require {origin}")
    with socket.socket() as check:
        check.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        check.bind((HOST, port))
    static = folder / "static"
    if platform == "web":
        shutil.copytree(WEB, static)
        (static / "mirabelle-config.js").write_text(
            "globalThis.MIRABELLE_API_BASE_URL = window.location.origin;\n"
        )
    else:
        static.mkdir()
    marker = secrets.token_hex(16).encode()
    (static / "ui-run.txt").write_bytes(marker)
    output = ROOT / "outputs/ui" / platform / mode
    output.mkdir(parents=True, exist_ok=True)
    env = dict(
        os.environ, MIRABELLE_UI_MODE=mode, MIRABELLE_TEST_BASE_URL=origin,
        MIRABELLE_UI_RUN_ID=marker.decode(), MIRABELLE_UI_USER=USER, MIRABELLE_UI_PASSWORD=PASSWORD,
    )
    if env.get("CI"):
        env.pop("MIRABELLE_UI_TEST_METHOD", None)
        env.pop("MIRABELLE_UI_TEST_FILTER", None)
    with (output / "server.log").open("w") as log:
        process = subprocess.Popen(
            ["java", "-jar", str(JAR)], cwd=folder, env=server_environment(folder, port, mode),
            stdout=log, stderr=subprocess.STDOUT,
        )
        try:
            wait_for_server(process, port, mode, marker)
            seed(port, mode)
            print(f"{platform} {mode} fixture ready at {origin}", flush=True)
            if serve:
                process.wait()
                raise RuntimeError("Test server stopped")
            subprocess.run(COMMANDS[platform], check=True, cwd=ROOT, env=env)
            if process.poll() is not None:
                raise RuntimeError("The test server stopped during the suite")
        finally:
            process.terminate()
            try:
                process.wait(timeout=10)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()


def android_test_failed(output):
    test_class = f"com.mirabelle.app.Android{output.name.title()}UiTest"
    for path in output.glob("results/**/TEST-*.xml"):
        try:
            root = ET.parse(path)
        except ET.ParseError:
            return False
        for case in root.iter("testcase"):
            if case.get("classname") == test_class and any(
                child.tag in {"failure", "error"} for child in case
            ):
                return True
    return False


def archive_attempt(output, attempt):
    target = output.parent / "retries" / f"{output.name}-{attempt}"
    target.parent.mkdir(exist_ok=True)
    if target.exists():
        target = target.with_name(f"{target.name}-{secrets.token_hex(4)}")
    output.rename(target)


def run_mode(args, mode, retries):
    output = ROOT / "outputs/ui" / args.platform / mode
    if retries and output.exists():
        archive_attempt(output, "previous")
    for attempt in range(1, retries + 2):
        with tempfile.TemporaryDirectory(prefix="mirabelle-ui-") as work:
            folder = Path(work) / "server"
            folder.mkdir()
            try:
                run(args.platform, mode, folder, args.serve)
                return
            except subprocess.CalledProcessError:
                if attempt > retries or not android_test_failed(output):
                    raise
                archive_attempt(output, attempt)
                print(f"::warning::Android {mode} UI tests failed on attempt {attempt}. "
                      f"Retrying with a fresh server ({attempt + 1}/{retries + 1}).", flush=True)


def run_modes(args, retries):
    failed = []
    for mode in [args.mode] if args.mode else ["main", "auth"]:
        try:
            run_mode(args, mode, retries)
        except subprocess.CalledProcessError as error:
            failed.append(mode)
            print(error, file=sys.stderr)
    return failed


def run_ios_tests(args):
    print("Building the iOS test bundle", flush=True)
    subprocess.run(["iosApp/scripts/build-ui.sh"], check=True, cwd=ROOT)
    if not args.ios_kotlin:
        return run_modes(args, 0)

    print("Running Kotlin simulator tests alongside iPhone tests", flush=True)
    with subprocess.Popen([
        "./gradlew", ":shared:iosSimulatorArm64Test", ":composeApp:iosSimulatorArm64Test",
        "--no-daemon",
    ], cwd=ROOT) as kotlin:
        failed = run_modes(args, 0)
        if kotlin.wait() != 0:
            failed.append("Kotlin simulator tests")
    return failed


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("platform", choices=PORTS)
    parser.add_argument("--mode", choices=["main", "auth"])
    parser.add_argument("--serve", action="store_true", help="Keep a fixture open for debugging")
    parser.add_argument("--ios-kotlin", action="store_true",
                        help="Run the Kotlin simulator tests alongside the full iOS UI suite")
    args = parser.parse_args()
    if args.serve and not args.mode:
        parser.error("--serve requires --mode")
    if args.ios_kotlin and (args.platform != "ios" or args.mode or args.serve):
        parser.error("--ios-kotlin requires the full iOS suite")
    retries = 0
    if args.platform == "android" and not args.serve:
        value = os.environ.get("MIRABELLE_ANDROID_UI_RETRIES", "0")
        if value not in {"0", "1", "2"}:
            parser.error("MIRABELLE_ANDROID_UI_RETRIES must be 0, 1 or 2")
        retries = int(value)
    if args.platform == "ios" and not args.serve:
        failed = run_ios_tests(args)
    else:
        failed = run_modes(args, retries)
    if failed:
        sys.exit(f"{args.platform} UI tests failed in {', '.join(failed)}")


if __name__ == "__main__":
    signal.signal(signal.SIGTERM, signal.default_int_handler)
    try:
        main()
    except KeyboardInterrupt:
        sys.exit(130)
