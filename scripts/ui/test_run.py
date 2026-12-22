from contextlib import ExitStack
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import unittest
from unittest.mock import Mock, patch

from ios_simulator import select_device
import run
import verify


class SimulatorTest(unittest.TestCase):
    def setUp(self):
        self.old = "com.apple.CoreSimulator.SimRuntime.iOS-18-2"
        self.new = "com.apple.CoreSimulator.SimRuntime.iOS-27-2"
        older = {"name": "iPhone 16", "identifier": "phone-16"}
        preferred = {"name": "iPhone 17 Pro", "identifier": "phone-17"}
        self.runtimes = [
            dict(identifier=self.old, version="18.2", isAvailable=True, supportedDeviceTypes=[older]),
            dict(identifier=self.new, version="27.2", isAvailable=True, supportedDeviceTypes=[preferred]),
        ]

    def test_default_prefers_the_latest_compatible_iphone(self):
        self.assertEqual(select_device(self.runtimes), ("phone-17", self.new))
        self.runtimes[-1]["isAvailable"] = False
        self.assertEqual(select_device(self.runtimes), ("phone-16", self.old))

    def test_explicit_overrides_must_be_compatible(self):
        self.assertEqual(select_device(self.runtimes, self.old), ("phone-16", self.old))
        self.assertEqual(select_device(self.runtimes, device_id="phone-16"), ("phone-16", self.old))
        with self.assertRaisesRegex(ValueError, "No compatible iPhone"):
            select_device(self.runtimes, self.old, "phone-17")


class RunnerTest(unittest.TestCase):
    def test_external_target_stops_before_server_start(self):
        with patch.dict(os.environ, MIRABELLE_TEST_BASE_URL="https://example.invalid"):
            with self.assertRaisesRegex(ValueError, "require http://127.0.0.1"):
                run.run("android", "main", Path("."), False)

    def test_server_uses_disposable_paths_and_no_inherited_provider(self):
        with patch.dict(os.environ, MIRABELLE_AI_API_KEY="unused", MIRABELLE_DB_PATH="real.db"):
            env = run.server_environment(Path("isolated"), 8081, "main")
        self.assertEqual(env["MIRABELLE_BIND_HOST"], "127.0.0.1")
        self.assertEqual(env["MIRABELLE_DB_PATH"], "isolated/test.db")
        self.assertEqual(env["MIRABELLE_IMAGE_ROOT"], "isolated/images")
        self.assertNotIn("MIRABELLE_AI_API_KEY", env)
        self.assertEqual(env["MIRABELLE_AUTH_MODE"], "disabled")
        auth = run.server_environment(Path("isolated"), 8081, "auth")
        self.assertEqual(auth["MIRABELLE_AUTH_MODE"], "basic")
        self.assertEqual(auth["MIRABELLE_AUTH_ALLOW_DISABLED"], "false")
        self.assertNotEqual(env["MIRABELLE_AUTH_SESSION_SECRET"], auth["MIRABELLE_AUTH_SESSION_SECRET"])

    def test_rejects_another_listening_server(self):
        process = Mock()
        process.poll.return_value = None
        with patch.object(run, "request", return_value=b"other-run") as request:
            with self.assertRaisesRegex(RuntimeError, "another run"):
                run.wait_for_server(process, 8081, "main", b"this-run")
        request.assert_called_once_with(8081, "/ui-run.txt", "main")

    def test_occupied_port_stops_before_server_or_seed(self):
        with socket.socket() as listener:
            listener.bind((run.HOST, 0))
            listener.listen()
            port = listener.getsockname()[1]
            with patch.dict(run.PORTS, ios=port), patch.object(run, "seed") as seed:
                with patch("subprocess.Popen") as start, self.assertRaises(OSError):
                    run.run("ios", "main", Path("."), False)
                start.assert_not_called()
                seed.assert_not_called()

    @patch.dict(os.environ, CI="true", MIRABELLE_UI_TEST_FILTER="one")
    @patch.dict(run.PORTS, ios=0)
    @patch("subprocess.Popen")
    @patch("subprocess.run", side_effect=subprocess.CalledProcessError(1, ["test"]))
    def test_failed_suite_stops_its_server_and_keeps_ci_unfiltered(self, execute, start):
        with tempfile.TemporaryDirectory() as work, patch.object(run, "ROOT", Path(work)):
            with patch.object(run, "wait_for_server"), patch.object(run, "seed"):
                with self.assertRaises(subprocess.CalledProcessError):
                    run.run("ios", "main", Path(work), False)
            start.return_value.terminate.assert_called_once_with()
            start.return_value.wait.assert_called_once_with(timeout=10)
            env = execute.call_args.kwargs["env"]
            self.assertNotIn("MIRABELLE_UI_TEST_FILTER", env)
            self.assertEqual(env["MIRABELLE_UI_RUN_ID"], (Path(work) / "static/ui-run.txt").read_text())

    def test_mobile_wrappers_require_the_correct_disposable_server(self):
        for platform in ("ios", "android"):
            port = run.PORTS[platform]
            origin = f"http://{run.HOST}:{port}"
            with self.subTest(platform=platform), patch.dict(
                os.environ, MIRABELLE_TEST_BASE_URL=origin, MIRABELLE_UI_MODE="auth",
                MIRABELLE_UI_RUN_ID="",
            ), patch.object(run, "request") as fetch:
                with self.assertRaisesRegex(ValueError, "test run ID"):
                    verify.verify(platform)
                fetch.assert_not_called()
                os.environ["MIRABELLE_UI_RUN_ID"] = "a" * 32
                fetch.return_value = b"other server"
                with self.assertRaisesRegex(ValueError, "another run"):
                    verify.verify(platform)
                fetch.return_value = b"a" * 32
                verify.verify(platform)
                fetch.assert_called_with(port, "/ui-run.txt", "auth")


class IosRunnerTest(unittest.TestCase):
    def setUp(self):
        patches = ExitStack()
        self.addCleanup(patches.close)
        self.build = patches.enter_context(patch("subprocess.run"))
        self.start = patches.enter_context(patch("subprocess.Popen"))
        self.execute = patches.enter_context(patch.object(run, "run"))
        patches.enter_context(patch("sys.stderr"))
        patches.enter_context(patch("sys.stdout"))
        self.events = []

        self.build.side_effect = lambda *args, **kwargs: self.events.append("build")
        process = self.start.return_value
        process.__enter__.return_value = process
        self.start.side_effect = lambda *args, **kwargs: self.events.append("start") or process
        process.wait.side_effect = self.wait_for_kotlin
        self.kotlin_status = 0
        self.failed_mode = None
        self.execute.side_effect = self.run_ui_mode

    def wait_for_kotlin(self):
        self.events.append("wait")
        return self.kotlin_status

    def run_ui_mode(self, platform, mode, folder, serve):
        self.assertEqual(platform, "ios")
        self.assertTrue(folder.is_dir())
        self.events.append(mode)
        if mode == self.failed_mode:
            raise subprocess.CalledProcessError(1, ["test"])

    def run_command(self, *args):
        with patch("sys.argv", ["run.py", *args]):
            run.main()

    def test_local_ios_builds_once_and_runs_both_modes(self):
        self.run_command("ios")

        self.build.assert_called_once_with(["iosApp/scripts/build-ui.sh"], check=True, cwd=run.ROOT)
        self.start.assert_not_called()
        self.assertEqual(self.events, ["build", "main", "auth"])

    def test_selected_mode_builds_once_without_kotlin(self):
        self.run_command("ios", "--mode", "auth")

        self.assertEqual(self.events, ["build", "auth"])

    def test_kotlin_starts_after_build_and_is_waited_on_after_ui(self):
        self.run_command("ios", "--ios-kotlin")

        self.start.assert_called_once_with(
            [
                "./gradlew",
                ":shared:iosSimulatorArm64Test",
                ":composeApp:iosSimulatorArm64Test",
                "--no-daemon",
            ],
            cwd=run.ROOT,
        )
        self.assertEqual(self.events, ["build", "start", "main", "auth", "wait"])

    def test_ui_failure_still_runs_auth_and_waits_for_kotlin(self):
        self.failed_mode = "main"

        with self.assertRaisesRegex(SystemExit, "failed in main"):
            self.run_command("ios", "--ios-kotlin")

        self.assertEqual(self.events, ["build", "start", "main", "auth", "wait"])
        fixtures = [call.args[2] for call in self.execute.call_args_list]
        self.assertNotEqual(*fixtures)
        self.assertTrue(all(not folder.exists() for folder in fixtures))

    def test_kotlin_failure_fails_the_run_after_both_ui_modes(self):
        self.kotlin_status = 1

        with self.assertRaises(SystemExit) as failure:
            self.run_command("ios", "--ios-kotlin")

        self.assertNotIn(failure.exception.code, (None, 0))
        self.assertEqual(self.events, ["build", "start", "main", "auth", "wait"])

    def test_serve_starts_its_fixture_without_building(self):
        self.run_command("ios", "--mode", "auth", "--serve")

        self.assertEqual(self.events, ["auth"])
        self.assertTrue(self.execute.call_args.args[3])

    def test_kotlin_flag_requires_full_ios_run(self):
        commands = (
            ["android"],
            ["web"],
            ["ios", "--mode", "auth"],
            ["ios", "--mode", "main", "--serve"],
        )
        for args in commands:
            with self.subTest(args=args), self.assertRaises(SystemExit) as failure:
                self.run_command(*args, "--ios-kotlin")
            self.assertEqual(failure.exception.code, 2)
        self.assertEqual(self.events, [])


class AndroidRetryTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)
        self.output = self.root / "outputs/ui/android"
        self.modes = []
        self.fixtures = []

    def run_suite(self, outcomes, retries="2", *, fails=False):
        remaining = iter(outcomes)

        def execute(platform, mode, folder, serve):
            self.modes.append(mode)
            self.fixtures.append(folder)
            result = next(remaining)
            if result is not None:
                report = self.output / mode / "results/TEST-suite.xml"
                report.parent.mkdir(parents=True, exist_ok=True)
                classname = f"com.mirabelle.app.Android{mode.title()}UiTest"
                detail = "" if result == "pass" else f"<{result}/>"
                report.write_text(
                    f'<testsuite><testcase classname="{classname}" name="testUi">'
                    f"{detail}</testcase></testsuite>"
                )
            if result != "pass":
                raise subprocess.CalledProcessError(1, ["test"])

        env = {"CI": "true"}
        if retries is not None:
            env["MIRABELLE_ANDROID_UI_RETRIES"] = retries
        with patch.dict(os.environ, env, clear=True), patch.object(run, "ROOT", self.root):
            with patch("sys.argv", ["run.py", "android"]), patch("sys.stderr"), patch("sys.stdout"):
                with patch.object(run, "run", side_effect=execute):
                    if fails:
                        with self.assertRaisesRegex(SystemExit, "failed in main"):
                            run.main()
                    else:
                        run.main()

    def test_retry_uses_fresh_fixture_and_keeps_failed_report(self):
        self.run_suite(["failure", "pass", "pass"])

        self.assertEqual(self.modes, ["main", "main", "auth"])
        self.assertEqual(len(set(self.fixtures)), 3)
        self.assertTrue(all(not folder.exists() for folder in self.fixtures))
        archived = self.output / "retries/main-1/results/TEST-suite.xml"
        self.assertIn("<failure", archived.read_text())
        self.assertNotIn("<failure", (self.output / "main/results/TEST-suite.xml").read_text())

    def test_persistent_failure_exhausts_retries_and_still_runs_auth(self):
        self.run_suite(["error", "error", "error", "pass"], fails=True)

        self.assertEqual(self.modes, ["main", "main", "main", "auth"])
        self.assertIn("<error", (self.output / "main/results/TEST-suite.xml").read_text())

    def test_auth_retry_does_not_repeat_main(self):
        self.run_suite(["pass", "failure", "pass"])

        self.assertEqual(self.modes, ["main", "auth", "auth"])

    def test_failure_without_report_does_not_retry(self):
        self.run_suite([None, "pass"], fails=True)

        self.assertEqual(self.modes, ["main", "auth"])

    def test_skipped_test_does_not_retry(self):
        self.run_suite(["skipped", "pass"], fails=True)

        self.assertEqual(self.modes, ["main", "auth"])

    def test_retry_ignores_report_from_previous_attempt(self):
        self.run_suite(["failure", None, "pass"], fails=True)

        self.assertEqual(self.modes, ["main", "main", "auth"])
        self.assertFalse((self.output / "main/results/TEST-suite.xml").exists())

    def test_retries_are_disabled_by_default(self):
        self.run_suite(["failure", "pass"], retries=None, fails=True)

        self.assertEqual(self.modes, ["main", "auth"])
