#!/usr/bin/env python3
"""Start a 10,000-task GridWeaver simulator run and save its measured result."""

import json
import os
import pathlib
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone

BASE_URL = os.environ.get("GRIDWEAVER_URL", "http://127.0.0.1:8080").rstrip("/")
TASKS = int(os.environ.get("GRIDWEAVER_TASKS", "10000"))
OUTPUT = pathlib.Path(__file__).resolve().parents[1] / "docs" / "results" / f"simulator-{TASKS}-tasks.json"


def request(path: str, method: str = "GET", payload=None):
    body = None if payload is None else json.dumps(payload).encode("utf-8")
    headers = {"Content-Type": "application/json"} if body is not None else {}
    req = urllib.request.Request(BASE_URL + path, data=body, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=30) as response:
        return json.loads(response.read().decode("utf-8"))


def main() -> int:
    if TASKS < 1 or TASKS > 60000:
        print("GRIDWEAVER_TASKS must be between 1 and 60000", file=sys.stderr)
        return 2

    started_local = datetime.now(timezone.utc).isoformat()
    try:
        accepted = request("/api/simulator/start", "POST", {"deviceCount": TASKS})
        print(f"Started run {accepted.get('runId')} ({TASKS} tasks)")
        while True:
            result = request("/api/simulator/status")
            if result.get("status") != "RUNNING":
                break
            print(
                f"Progress: {result.get('completedTasks', 0)}/"
                f"{result.get('requestedTasks', TASKS)} completed; "
                f"{result.get('failedTasks', 0)} failed",
                flush=True,
            )
            time.sleep(0.5)
    except (urllib.error.URLError, TimeoutError, ValueError) as exc:
        print(f"Load run failed: {exc}", file=sys.stderr)
        return 1

    report = {
        "measurementStartedAtUtc": started_local,
        "measurementCapturedAtUtc": datetime.now(timezone.utc).isoformat(),
        "baseUrl": BASE_URL,
        "result": result,
    }
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))
    print(f"\nSaved measured result to: {OUTPUT}")
    return 0 if result.get("status") == "COMPLETED" and result.get("failedTasks") == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
