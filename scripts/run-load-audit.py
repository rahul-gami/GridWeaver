#!/usr/bin/env python3
"""Run repeatable sequential GridWeaver load trials (10k/25k/50k by default).

This orchestrates the existing measured HTTP harness. It does not manufacture results: each trial must
finish successfully and the backend response is saved by run-10k-load.py. Use --tasks to change the matrix.
"""
import argparse
import json
import pathlib
import subprocess
import sys
import urllib.request
import urllib.error
from datetime import datetime, timezone

ROOT = pathlib.Path(__file__).resolve().parents[1]
RUNNER = ROOT / "scripts" / "run-10k-load.py"


def actuator_snapshot(base_url):
    snapshot = {}
    for metric in ("jvm.memory.used", "jvm.threads.live", "process.cpu.usage", "system.cpu.usage"):
        try:
            with urllib.request.urlopen(base_url.rstrip("/") + "/actuator/metrics/" + metric, timeout=5) as response:
                payload = json.loads(response.read().decode("utf-8"))
                snapshot[metric] = {"measurements": payload.get("measurements", []),
                                   "availableTags": payload.get("availableTags", [])}
        except (urllib.error.URLError, TimeoutError, ValueError):
            snapshot[metric] = None
    return snapshot


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--url", default="http://127.0.0.1:8080")
    parser.add_argument("--delay-ms", type=int, default=1000)
    parser.add_argument("--timeout-s", type=int, default=360)
    parser.add_argument("--tasks", nargs="+", type=int, default=[10000, 25000, 50000])
    args = parser.parse_args()
    if any(task < 1 or task > 60000 for task in args.tasks):
        parser.error("every --tasks value must be between 1 and 60000")
    started = datetime.now(timezone.utc).isoformat()
    trials = []
    for count in args.tasks:
        print(f"\n=== GridWeaver audit trial: {count:,} tasks ===", flush=True)
        before = actuator_snapshot(args.url)
        completed = subprocess.run([sys.executable, str(RUNNER), "--url", args.url,
                                    "--tasks", str(count), "--delay-ms", str(args.delay_ms),
                                    "--timeout-s", str(args.timeout_s)], check=False)
        result_path = ROOT / "docs" / "results" / f"simulator-{count}-tasks.json"
        after = actuator_snapshot(args.url)
        trial = {"tasks": count, "exitCode": completed.returncode, "actuatorBefore": before, "actuatorAfter": after,
                 "resultFile": str(result_path.relative_to(ROOT)) if result_path.exists() else None}
        if result_path.exists():
            report = json.loads(result_path.read_text(encoding="utf-8"))
            measured = report.get("result", {})
            trial.update({key: measured.get(key) for key in
                          ("status", "completedTasks", "failedTasks", "peakConcurrentTasks",
                           "durationMs", "throughputTasksPerSecond", "averageTaskLatencyMs",
                           "p95TaskLatencyMs", "p99TaskLatencyMs", "maxTaskLatencyMs",
                           "javaVersion", "availableProcessors", "maxMemoryBytes")})
        trials.append(trial)
        if completed.returncode != 0:
            print("Stopping matrix: previous trial did not complete cleanly.", file=sys.stderr)
            break
    summary = {"startedAtUtc": started, "completedAtUtc": datetime.now(timezone.utc).isoformat(),
               "baseUrl": args.url, "simulatedIoDelayMs": args.delay_ms, "trials": trials,
               "note": "Measurements are from the backend HTTP API on this host; no values are estimated."}
    output = ROOT / "docs" / "results" / "load-audit-matrix.json"
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
    print(f"\nAudit matrix saved: {output}")
    return 0 if len(trials) == len(args.tasks) and all(t["exitCode"] == 0 for t in trials) else 1


if __name__ == "__main__":
    raise SystemExit(main())
