import contextlib
from io import StringIO
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import github_results


class GitHubResultsTest(unittest.TestCase):
    def test_junit_counts_each_test_and_reports_the_android_source_line(self):
        xml = """<testsuites><testsuite>
            <testcase name="passes"/>
            <testcase name="picker"><failure>at test(AndroidMainUiTest.kt:210)</failure></testcase>
            <testcase name="login"><error>private input</error></testcase>
            <testcase name="ignored"><skipped/></testcase>
        </testsuite></testsuites>"""
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "TEST-example.xml"
            path.write_text(xml)
            passed, total, failures = github_results.junit_results([path])
        self.assertEqual((passed, total), (1, 4))
        self.assertEqual(failures, ["picker (AndroidMainUiTest.kt:210) failure", "login error", "ignored skipped"])

    def test_xcode_reports_the_failed_test_without_its_input(self):
        summary = {
            "passedTests": 4,
            "totalTestCount": 5,
            "testFailures": [{"testName": "testRecipe()", "failureText": "private input"}],
        }
        with patch.object(Path, "glob", return_value=[Path("main-test.xcresult")]), patch(
            "subprocess.check_output", return_value=json.dumps(summary)
        ):
            self.assertEqual(github_results.xcode_results("main"), (4, 5, ["testRecipe()"]))

    def test_build_errors_exclude_unrelated_log_output(self):
        with tempfile.TemporaryDirectory() as work:
            path = Path(work) / "build.log"
            path.write_text("command line\n* What went wrong:\nTask failed\n> SDK missing\nother output\n")
            self.assertEqual(github_results.build_errors(path), ["Task failed", "> SDK missing"])

    def test_an_empty_or_partial_report_fails_and_escapes_control_characters(self):
        with contextlib.redirect_stdout(StringIO()) as output:
            self.assertTrue(github_results.report("web", (1, 1, [])))
            self.assertFalse(github_results.report("ios", (0, 0, [])))
            self.assertFalse(github_results.report("android", (0, 1, ["one%\r\n::notice::two"])))
        self.assertEqual(len(output.getvalue().splitlines()), 3)
        self.assertIn("one%25%0D%0A::notice::two", output.getvalue())
