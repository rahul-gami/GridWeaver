# GridWeaver — Virtual-Thread Performance Notes (Week 1)

## Day 14/15 Java 21 benchmark matrix

Executed 22 December 2026 against the running backend under Eclipse Temurin
`21.0.13.1+2-LTS`, Spring Boot 3.5.16, 8 logical processors and a 2 GB maximum JVM heap.
The 1000 ms simulated I/O delay was used for all trials.

| Tasks | Status | Failed | Peak concurrent | Duration | Throughput | Avg latency | p95/p99 | Max |
| ---: | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 10,000 | COMPLETED | 0 | 10,000 | 1140 ms | 8771.93/s | 1068.97 ms | 1093.98 ms | 1093.98 ms |
| 25,000 | COMPLETED | 0 | 25,000 | 1148 ms | 21777.00/s | 1028.13 ms | 1051.90 ms | 1051.90 ms |
| 50,000 | COMPLETED | 0 | 50,000 | 1138 ms | 43936.73/s | 1023.81 ms | 1046.39 ms | 1046.39 ms |

Raw results and host metadata are retained in `docs/results/simulator-10000-tasks.json`,
`docs/results/simulator-25000-tasks.json`, `docs/results/simulator-50000-tasks.json`, and
`docs/results/load-audit-matrix.json`.

## Objective

Exercise the virtual-thread execution path and provide a repeatable workload of 10,000 simulated telemetry tasks (Day 6), prepared so the same tool can be reused for the 50,000+ audit (Day 12). This is a development workload, not a production capacity claim.

## Execution model

- Java 21 `Executors.newVirtualThreadPerTaskExecutor()` is exposed as the `deviceVirtualThreadExecutor` Spring bean.
- `POST /api/simulator/start` accepts an optional `deviceCount` and an optional `simulatedIoDelayMs`. Defaults: `gridweaver.simulator.default-device-count` and 1 ms.
- The runtime upper bound is `gridweaver.simulator.max-device-count` (60,000 in the default profile, 1,000 in the test profile) and never more than 60,000.
- Each task runs on its own virtual thread, waits for the simulated I/O delay, creates one version-1 synthetic telemetry event, and passes it through `TelemetryIngestionService`.
- Tasks update the in-memory `DeviceRegistry`; they do not open real device or network connections.
- `GET /api/simulator/status` reports task counters, duration, throughput, average/p95/p99/max latency, **peak concurrent tasks**, Java version, processor count and maximum JVM heap.

## What changed on Day 7 (and why it matters for the numbers)

1. **Peak concurrency is now measured.** Earlier, a run of 10,000 tasks that each slept 1 ms could finish most tasks before the next ones started, so "10,000 concurrent" was not proven. The simulator now counts tasks in flight and reports the highest value as `peakConcurrentTasks`.
2. **The simulated delay is configurable.** Use `simulatedIoDelayMs` of about 1000 so that tasks overlap. The load script defaults to 1000 ms; the API default stays at 1 ms so quick runs remain quick.
3. **Latency percentiles use a fixed-memory histogram.** Previously every poll copied and sorted all latency samples, and the sample queue grew without limit. That cost grows quickly at 50,000+ tasks and would itself distort the audit. Average and maximum remain exact; p95/p99 are accurate to about 3% and never under-report.
4. **A run can no longer get stuck.** A task `Error` or a scheduling failure now ends the run as `FAILED` (with `errorMessage`) instead of leaving it `RUNNING` forever, which previously blocked every later run and made the load script loop indefinitely.
5. **The load script has an overall timeout**, understands `FAILED`, checks the backend first, and records client host details with the result.

## Day 5 — small-scale proof

`VirtualThreadConfigTest` verifies that work submitted to the configured executor runs on a virtual thread. `SimulatorIntegrationTest` exercises 100-task and 200-task concurrent workloads through the HTTP API, including peak-concurrency reporting and the `409` conflict rule.

## Day 6 — the 10,000-task run (to be executed on the target Mac)

Start the backend with Java 21 and the `local` profile, then from the repository root:

```bash
python3 scripts/run-10k-load.py
```

The script saves the API measurement, run parameters and client host details to:

```text
docs/results/simulator-10000-tasks.json
```

### Official measurement status

**Not yet recorded.** `docs/results/` is empty in the repository. The official Day 6 figures must come from the generated JSON on the target Mac. After the run, copy the following into this file (a table is provided below) and commit the JSON:

| Item | Value |
| --- | --- |
| Date and time (UTC) | _to be filled from the JSON_ |
| Host (model, CPU cores, RAM, OS) | _fill in; Day 1 notes record an Apple M2, 8 cores, 8 GB RAM_ |
| Java build | _from `javaVersion` in the JSON_ |
| Tasks / simulated delay | 10,000 / 1000 ms |
| Status, completed, failed | _from the JSON_ |
| Peak concurrent tasks | _from the JSON_ |
| Duration, throughput | _from the JSON_ |
| Latency avg / p95 / p99 / max | _from the JSON_ |

## Logic check performed during Day 7 preparation (not the official measurement)

While preparing Day 7, the real `SimulatorService`, `LatencyHistogram`, `DeviceRegistry` and `TelemetryIngestionService` classes were compiled and run in a plain Java 21 process, without Spring and without HTTP, on a Linux sandbox with **1 logical CPU** and a 964 MB heap (OpenJDK 21.0.13.1). Results of that in-process check:

| Run | Completed | Failed | Peak concurrent | Duration |
| --- | --- | --- | --- | --- |
| 10,000 tasks, 1000 ms delay | 10,000 | 0 | 10,000 | about 1.3 s |
| 50,000 tasks, 1000 ms delay | 50,000 | 0 | 50,000 | about 2.0 s |

This shows the counting and lifecycle logic is correct and that virtual threads overlap as intended. It is **not** a Day 6 or Day 12 deliverable: it bypassed Spring MVC, JSON and the HTTP stack, ran on different hardware, and must not be quoted as the project's benchmark. The official numbers are the ones produced by `scripts/run-10k-load.py` against the running backend.

## Interpretation and limitations

- Throughput is completed telemetry tasks divided by measured workload duration. With a 1000 ms delay it is dominated by the delay, so compare runs only when the delay is the same.
- Latency includes the simulated delay plus validation and the in-memory update.
- The workload reuses the 24 seeded devices; it does not create 10,000 distinct persistent device records or simulate 10,000 real TCP/MQTT connections. All tasks therefore update only 24 registry entries.
- Results depend on the host CPU, available memory, JVM, background load, and current application state.
- A successful run is evidence for this bounded in-process workload only. It is not evidence of Kafka, WebSocket, real-network, or production-scale capacity.
- Percentiles from the histogram can read up to about 3% high; they never read low.

## Week 1 technical notes

1. Keep the workload bounded by validated configuration; do not accept unbounded task counts from an API caller.
2. Use the same telemetry service for simulator and HTTP ingestion so validation and registry behavior remain consistent.
3. Keep backend device state authoritative; telemetry refreshes measurements without changing state-machine-owned fields.
4. Record failures, peak concurrency and latency instead of reporting only an optimistic success count.
5. Measurement code must not distort the measurement: keep status polling cheap and memory bounded.
6. Repeat the same workload after state-machine and Kafka integration because those components will change the cost per event.
