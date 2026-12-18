# GridWeaver — Week 1 Checkpoint (Day 7)

**Scope of this document:** what Week 1 (plan Days 1–7) delivered, what is verified and what is not, what was fixed on Day 7, and what Week 2 starts from. All figures and statuses below are taken from the repository, `DAILY_PROGRESS.md` and the verification actually performed; nothing is assumed.

## Status at a glance

| Plan day | Deliverable | Status |
| --- | --- | --- |
| 1 | Workspace, plan, Java 21, backend/frontend init | Done; checks recorded in the daily log. |
| 2 | Spring Boot skeleton, health, profiles, error handling | Done; log records 11 passing tests. |
| 3 | Device model, registry, 24 seeded devices, `/api/devices` | Done; log records 21 passing tests. |
| 4 | Telemetry validation, ingestion service, `/api/telemetry` | Implemented and committed. Its tests have not been confirmed on the developer machine. |
| 5 | Virtual-thread executor, simulator API | Implemented and committed. Tests not yet confirmed on the developer machine. |
| 6 | 10,000-task runner, measurement script | Implemented and committed. **No official 10,000-task measurement exists yet.** |
| 7 | Stabilization, bug fixes, documentation, checkpoint | Prepared (this checkpoint). Needs `./mvnw test` and the 10,000-task run on the developer machine. |

## Requirement R1 (Java 21 virtual-thread ingestion)

| Acceptance evidence required | State |
| --- | --- |
| Configurable simulator and ingestion API on virtual threads | Done. |
| At least 10,000 simulated concurrent tasks in Week 1 | Capability is in place and logic-checked; **the measured result on the target machine is still to be produced** (`python3 scripts/run-10k-load.py`). |
| Measured result with configuration and observations | Pending that run. The script now records parameters, client host details, peak concurrency, latency percentiles and the Java build. |

## Defects found in Week 1 code and fixed on Day 7

| # | Defect | Effect | Fix |
| --- | --- | --- | --- |
| 1 | Concurrency was never measured. | "10,000 concurrent" could not be shown: 1 ms tasks can finish before later ones start. | Count tasks in flight and report `peakConcurrentTasks`; add configurable `simulatedIoDelayMs`. |
| 2 | A task `Error` or a scheduling failure left the run `RUNNING` forever. | Every later start returned `409`, and the load script polled forever. | Publish one immutable final outcome in a `finally` path; new `FAILED` status with `errorMessage`. |
| 3 | Run status and completion timestamp were written separately. | A poll could see a finished time next to `RUNNING`. | Status, time and error are read from a single immutable outcome. |
| 4 | Every status poll copied and sorted all latency samples; the sample queue was unbounded. | Polling cost grew with run size and would distort the 50,000+ audit. | Fixed-memory `LatencyHistogram` (exact mean/max, p95/p99 within about 3%). |
| 5 | The load script had no timeout, did not understand `FAILED`, and hid HTTP error bodies. | Could hang; confusing failures. | Overall timeout, health pre-check, HTTP error details, host details in the result, exit codes. |
| 6 | `application-test.yml` lived in `src/main/resources`. | The test profile was shipped inside the production jar. | Moved to `src/test/resources`. |
| 7 | If the executor refused the run (for example during shutdown), `start()` had already recorded the run as current and it was never finished. | Simulator locked in `RUNNING`; every later start returned `409`. | The run is marked `FAILED` immediately and the error is raised as `RejectedExecutionException` (HTTP `500`), so a server fault is not reported as the client conflict `409`. |
| 8 | Documentation drifted from the repository. | `DAILY_PROGRESS.md` said Days 4–6 were "Not committed" although they are committed and pushed; the plan listed a different repository URL; a one-off `APPLY_CHANGES.md` sat in the repo root. | Log reconciled with git, URL corrected, helper file removed. |

## Known limitations carried forward (not fixed on Day 7, by design)

- **No duplicate-event or out-of-order handling.** A late event with an older `occurredAt` overwrites newer values. This is stated in `docs/API.md` and is scheduled with the Kafka consumer work (plan Day 18). Adding a stale-event rule now would conflict with the existing integration test timestamps; see `docs/TESTING.md`.
- **The simulator only touches the 24 seeded devices.** It is a task-concurrency workload, not 10,000 distinct devices or real network connections.
- **`/api/health` reports the simulator as `AVAILABLE` statically**; it does not yet show a running workload.
- **Frontend is still the placeholder shell.** The Leaflet map starts at plan Day 13.
- **Maven Wrapper downloads Maven from Maven Central on first use.** The first `./mvnw` run needs internet access.

## Verification performed for Day 7

| Check | Result |
| --- | --- |
| Frontend `npm run lint` and `npm run build` | Passed in the preparation environment. |
| Real `SimulatorService`, `LatencyHistogram`, `DeviceRegistry`, `TelemetryIngestionService` compiled with `javac` 21 against annotation stand-ins, then exercised by a behavioural harness (lifecycle, failure paths, 10,000 and 50,000 tasks) | Passed. See `docs/PERFORMANCE.md` for what this does and does not prove. |
| `LatencyHistogramTest` and `SimulatorServiceTest` (16 tests) compiled and executed with lightweight stand-ins for JUnit and AssertJ | 16 of 16 passed. |
| `scripts/run-10k-load.py` against a scripted fake backend (success, `FAILED`, timeout, `409`, unreachable backend, invalid arguments) | Passed. |
| **`./mvnw test` with real Spring Boot, JUnit and AssertJ** | **Not run.** Maven Central is not reachable from the preparation environment. Run it on the developer machine before committing. |
| **Official 10,000-task measurement** | **Not run.** Needs the running backend on the target machine. |

## What Week 2 starts from

- Plan Day 8 (21 Dec): battery state model and Spring State Machine configuration. The registry already separates telemetry fields from state-machine-owned fields (`DeviceStateSnapshot.withTelemetry` preserves `currentState`, `previousState`, `changedAt`, `reason`, `stateVersion`), so the state machine can become their sole writer.
- Re-run the 10,000-task workload after the state machine is added, because it will change the cost per event.
- Mid-project review: the company date is still unconfirmed; confirm it with Infotact.

## Exit checklist before committing Day 7

1. `cd backend && ./mvnw test && ./mvnw package` all green.
2. Start the backend (`local` profile) and run `python3 scripts/run-10k-load.py`; confirm `status` is `COMPLETED`, `failedTasks` is 0 and `peakConcurrentTasks` is close to 10,000.
3. Fill the results table in `docs/PERFORMANCE.md` from `docs/results/simulator-10000-tasks.json`.
4. `cd frontend && npm run lint && npm run build`.
5. `git status`, review the diff, then commit and push.
