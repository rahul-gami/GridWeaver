# GridWeaver — Week 1 Virtual-Thread Performance Notes

## Objective

Exercise the Day 5 virtual-thread execution path and provide a repeatable Day 6 workload of 10,000 simulated telemetry tasks. This is a development workload, not a production capacity claim.

## Execution model

- Java 21 `Executors.newVirtualThreadPerTaskExecutor()` is exposed as the `deviceVirtualThreadExecutor` Spring bean.
- `POST /api/simulator/start` accepts an optional `deviceCount`; if omitted, `gridweaver.simulator.default-device-count` is used.
- The configured `gridweaver.simulator.max-device-count` is the runtime upper bound (60,000 in the default profile; lower in tests).
- Each task runs on its own virtual thread, waits for a short simulated I/O interval, creates one version-1 synthetic telemetry event, and passes it through `TelemetryIngestionService`.
- Tasks update the in-memory `DeviceRegistry`; they do not open real device/network connections.
- `GET /api/simulator/status` reports submitted/completed/failed tasks, duration, throughput, average and p95 task latency, Java version, processor count, and maximum JVM heap.

## Day 5 — small-scale proof

`VirtualThreadConfigTest` verifies that work submitted to the configured executor runs on a virtual thread. `SimulatorIntegrationTest` exercises a 100-task concurrent workload through the HTTP API and checks that all events complete without errors. These tests are included in the backend test suite; their execution still needs confirmation on the developer machine if the build environment cannot download Maven dependencies.

## Day 6 — 10,000-task run

Start the backend using Java 21 and the `local` profile, then execute from the repository root:

```bash
python3 scripts/run-10k-load.py
```

The script polls the run and saves the actual API measurement to:

```text
docs/results/simulator-10000-tasks.json
```

### Measurement status

**Not yet measured in the packaging environment.** The supplied environment could not download the Maven Wrapper distribution from Maven Central, so the Spring Boot application could not be launched here. No throughput, latency, or completion figures are fabricated in this document. Run the script on the target Mac after the backend starts, then retain the generated JSON and add the host model, memory, OS, and exact Java build to the Week 1 review notes.

## Interpretation and limitations

- Throughput is completed telemetry tasks divided by measured workload duration.
- Average and p95 latency are per-task elapsed times, including the simulator's synthetic 1 ms wait and in-memory validation/update path.
- The workload reuses the seeded device catalog; it does not create 10,000 distinct persistent device records or simulate 10,000 real TCP/MQTT connections.
- Results depend on the host CPU, available memory, JVM, background load, and current application state.
- A successful 10,000-task run is evidence for this bounded in-process workload only. It is not evidence of Kafka, WebSocket, real-network, or production-scale capacity.

## Week 1 technical notes

1. Keep the workload bounded by validated configuration; do not accept unbounded task counts from an API caller.
2. Use the same telemetry service for simulator and HTTP ingestion so validation and registry behavior remain consistent.
3. Keep backend device state authoritative; telemetry refreshes measurements without changing state-machine-owned fields.
4. Record failures and measured latency instead of reporting only an optimistic success count.
5. Repeat the same workload after future state-machine/Kafka integration because those components will change the cost per event.
