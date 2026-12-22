#!/usr/bin/env python3
"""Check that the test runner owns the mobile endpoint before installing an app."""

import argparse
import os
import re

import run


def verify(platform):
    port = run.PORTS[platform]
    origin = f"http://{run.HOST}:{port}"
    marker = os.environ.get("MIRABELLE_UI_RUN_ID", "")
    mode = os.environ.get("MIRABELLE_UI_MODE")
    if os.environ.get("MIRABELLE_TEST_BASE_URL") != origin or mode not in ("main", "auth"):
        raise ValueError(f"Run scripts/ui/run.py {platform} to use a local test endpoint")
    if not re.fullmatch(r"[a-f0-9]{32}", marker):
        raise ValueError("Missing or invalid test run ID")
    if run.request(port, "/ui-run.txt", mode) != marker.encode():
        raise ValueError("The server belongs to another run")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("platform", choices=("android", "ios"))
    verify(parser.parse_args().platform)
