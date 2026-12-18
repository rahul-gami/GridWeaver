#!/usr/bin/env python3
"""Run a GridWeaver virtual-thread workload and save the measured result.

Defaults to the Day 6 workload: 10,000 simulated tasks, each waiting 1000 ms so that the tasks genuinely
overlap and the backend can report a real peak concurrency. The result (including host details needed for
an honest performance report) is written to docs/results/simulator-<tasks>-tasks.json.

Examples:
    python3 scripts/run-10k-load.py
    python3 scripts/run-10k-load.py --tasks 50000 --delay-ms 1000
    GRIDWEAVER_URL=http://127.0.0.1:8080 GRIDWEAVER_TASKS=5000 python3 scripts/run-10k-load.py

Exit code: 0 only when the run COMPLETED with zero failed tasks; otherwise non-zero.
"""

import argparse
import json
import os
import pathlib
import platform
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone

MAX_TASKS = 60000
MAX_DELAY_MS = 5000
POLL_SECONDS = 0.5
MAX_CONSECUTIVE_POLL_ERRORS = 5
REPO_ROOT = pathlib.Path(__file__).resolve().parents[1]


class LoadRunError(Exception):
    """A problem that should be reported to the user without a stack trace."""


def env_int(name: str, default: int) -> int:
    raw = os.environ.get(name)
    if raw is None or raw.strip() == "":
        return default
    try:
        return int(raw)
    except ValueError:
        raise SystemExit(f"{name} must be an integer, got {raw!r}")


def parse_args(argv=None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--url", default=os.environ.get("GRIDWEAVER_URL", "http://127.0.0.1:8080"),
                        help="backend base URL (env GRIDWEAVER_URL)")
    parser.add_argument("--tasks", type=int, default=env_int("GRIDWEAVER_TASKS", 10000),
                        help=f"virtual-thread tasks, 1..{MAX_TASKS} (env GRIDWEAVER_TASKS, default 10000)")
    parser.add_argument("--delay-ms", type=int, default=env_int("GRIDWEAVER_DELAY_MS", 1000),
                        help=f"simulated I/O delay per task, 0..{MAX_DELAY_MS} ms (env GRIDWEAVER_DELAY_MS, default 1000)")
    parser.add_argument("--timeout-s", type=int, default=env_int("GRIDWEAVER_TIMEOUT_S", 300),
                        help="give up if the run is still going after this many seconds (default 300)")
    args = parser.parse_args(argv)
    args.url = args.url.rstrip("/")
    if not 1 <= args.tasks <= MAX_TASKS:
        parser.error(f"--tasks must be between 1 and {MAX_TASKS}")
    if not 0 <= args.delay_ms <= MAX_DELAY_MS:
        parser.error(f"--delay-ms must be between 0 and {MAX_DELAY_MS}")
    if args.timeout_s < 1:
        parser.error("--timeout-s must be at least 1")
    return args


def request(base_url: str, path: str, method: str = "GET", payload=None, timeout: float = 30.0):
    body = None if payload is None else json.dumps(payload).encode("utf-8")
    headers = {"Content-Type": "application/json"} if body is not None else {}
    req = urllib.request.Request(base_url + path, data=body, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode("utf-8", errors="replace")[:500]
        raise LoadRunError(f"{method} {path} returned HTTP {exc.code}: {detail}") from exc


def host_details() -> dict:
    return {
        "os": platform.platform(),
        "machine": platform.machine(),
        "processor": platform.processor() or None,
        "logicalCpus": os.cpu_count(),
        "python": platform.python_version(),
    }


def run(args: argparse.Namespace) -> int:
    try:
        health = request(args.url, "/api/health", timeout=10.0)
    except (urllib.error.URLError, TimeoutError, ConnectionError) as exc:
        raise LoadRunError(
            f"Cannot reach the backend at {args.url} ({exc}). "
            "Start it first: cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local"
        ) from exc
    print(f"Backend reachable: status={health.get('status')} java={health.get('javaVersion')} "
          f"profiles={health.get('activeProfiles')}")

    started_utc = datetime.now(timezone.utc).isoformat()
    accepted = request(args.url, "/api/simulator/start", "POST",
                       {"deviceCount": args.tasks, "simulatedIoDelayMs": args.delay_ms})
    print(f"Started run {accepted.get('runId')}: {args.tasks} tasks, {args.delay_ms} ms simulated I/O delay each")

    deadline = time.monotonic() + args.timeout_s
    poll_errors = 0
    result = accepted
    while True:
        if time.monotonic() > deadline:
            raise LoadRunError(
                f"Run did not finish within {args.timeout_s} s (last status: {result.get('status')}, "
                f"{result.get('completedTasks')}/{args.tasks} completed). Nothing was saved."
            )
        try:
            result = request(args.url, "/api/simulator/status")
            poll_errors = 0
        except (urllib.error.URLError, TimeoutError, ConnectionError) as exc:
            poll_errors += 1
            if poll_errors >= MAX_CONSECUTIVE_POLL_ERRORS:
                raise LoadRunError(f"Lost contact with the backend while polling: {exc}") from exc
            time.sleep(POLL_SECONDS)
            continue
        if result.get("status") != "RUNNING":
            break
        print(f"Progress: {result.get('completedTasks', 0)}/{result.get('requestedTasks', args.tasks)} completed; "
              f"{result.get('failedTasks', 0)} failed; peak concurrent so far {result.get('peakConcurrentTasks', 0)}",
              flush=True)
        time.sleep(POLL_SECONDS)

    report = {
        "measurementStartedAtUtc": started_utc,
        "measurementCapturedAtUtc": datetime.now(timezone.utc).isoformat(),
        "baseUrl": args.url,
        "parameters": {"tasks": args.tasks, "simulatedIoDelayMs": args.delay_ms},
        "clientHost": host_details(),
        "result": result,
    }
    output = REPO_ROOT / "docs" / "results" / f"simulator-{args.tasks}-tasks.json"
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")

    print(json.dumps(result, indent=2))
    print(f"\nSaved measured result to: {output}")

    status = result.get("status")
    failed = result.get("failedTasks")
    peak = result.get("peakConcurrentTasks", 0)
    print(f"Verdict: status={status}, failedTasks={failed}, peakConcurrentTasks={peak} of {args.tasks} requested")
    if status == "FAILED":
        print(f"Run FAILED: {result.get('errorMessage')}", file=sys.stderr)
    if status == "COMPLETED" and failed == 0 and args.delay_ms >= 500 and peak < args.tasks * 0.5:
        print("Note: fewer than half of the tasks overlapped. The result is valid, but it does not demonstrate "
              "the full concurrency target; check CPU load or increase --delay-ms.", file=sys.stderr)
    return 0 if status == "COMPLETED" and failed == 0 else 1


def main(argv=None) -> int:
    args = parse_args(argv)
    try:
        return run(args)
    except LoadRunError as exc:
        print(f"Load run failed: {exc}", file=sys.stderr)
        return 1
    except (urllib.error.URLError, TimeoutError, ConnectionError, ValueError) as exc:
        print(f"Load run failed: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
