# GridWeaver — Testing Guide

This guide is a living document. It covers what exists through Day 7; state-machine, Kafka, WebSocket and frontend test sections are added as those features arrive.

## How to run everything

```bash
# Backend (Java 21 required)
cd backend
./mvnw test        # unit + WebMvc + Spring Boot integration tests
./mvnw package     # also builds the jar

# Frontend
cd ../frontend
npm install
npm run lint
npm run build      # tsc -b && vite build

# Repeatable load measurement (backend must be running with the local profile)
cd ..
python3 scripts/run-10k-load.py
```

A change is only reported as verified after these commands pass on the developer machine. Any command that could not be run must be recorded with its exact cause in `DAILY_PROGRESS.md`.

## Backend test inventory

| Test class | Kind | What it protects |
| --- | --- | --- |
| `GridWeaverApplicationTests` | Spring context | The application context starts. |
| `GridWeaverPropertiesTest` | Unit | Configuration defaults and validation limits. |
| `GlobalExceptionHandlerTest` | Unit | Error envelope and HTTP status mapping. |
| `HealthControllerTest`, `HealthEndpointIntegrationTest` | WebMvc / integration | `/api/health` contents and component statuses. |
| `DeviceDomainValidationTest` | Unit | Device and snapshot validation rules. |
| `DeviceRegistryTest` | Unit | Thread-safe registry, filters, sorting, atomic updates. |
| `DeviceControllerTest`, `DeviceIntegrationTest` | WebMvc / integration | `/api/devices` contract and the 24 seeded devices. |
| `TelemetryIngestionServiceTest` | Unit | Telemetry validation and the rule that state-machine-owned fields are untouched. |
| `TelemetryControllerTest`, `TelemetryIntegrationTest` | WebMvc / integration | `/api/telemetry` contract end to end. |
| `VirtualThreadConfigTest` | Unit | The executor really runs tasks on virtual threads. |
| `LatencyHistogramTest` | Unit (Day 7) | Percentile accuracy (within about 3%), exact mean/max, empty and negative inputs, concurrent recording. |
| `SimulatorServiceTest` | Unit (Day 7) | Run lifecycle: counters, peak concurrency, conflict rule, validation, `COMPLETED_WITH_ERRORS`, `FAILED` on a task `Error`, no stuck run after failure or scheduling failure. |
| `SimulatorIntegrationTest` | Integration (Day 7) | HTTP contract: 100-task run, peak concurrency over HTTP, `409` while running, `400` for out-of-range counts and delays. |
| `BatteryTransitionTableTest` | Unit (Day 8) | The explicit transition table: ten transitions, no duplicates, fault priority, reset-only exit from `FAULT`, direct charge/discharge switch, every state reachable. |
| `DeviceStateSnapshotTransitionTest` | Unit (Day 8) | `withTransition`: previous state, time, reason, version +1, telemetry preserved, original unchanged. |
| `BatteryPropertiesTest` | Unit (Day 8) | Guard-threshold defaults and validation (ranges, low below full, no negative power). |
| `BatteryStateMachineServiceTest` | Spring integration (Day 8) | The real Spring State Machine inside the real application context behaves exactly like the table for all 20 (state, event) pairs; versioned snapshots; full lifecycle through fault and reset; 400 concurrent evaluations on virtual threads stay isolated. |

`SimulatorServiceTest` and `LatencyHistogramTest` need no Spring context, so they run in well under a few seconds each. Every simulator integration test waits for its own run to finish because the Spring context (and therefore the single active simulator run) is shared between test classes.

## Test configuration

`backend/src/test/resources/application-test.yml` is the `test` profile: ephemeral port, `max-device-count: 1000`, `default-device-count: 5`. It lives under `src/test` so it is not packaged into the application jar. (Before Day 7 it was under `src/main/resources` and shipped inside the jar.)

## Known gaps (deliberately deferred)

- No test yet for out-of-order or duplicate telemetry. The ingestion path intentionally does not claim duplicate-event handling or reordering protection; both arrive with the Kafka pipeline (plan Day 18). A "reject stale event" rule cannot be added in isolation because seeded devices are stamped with the application start time and `TelemetryIntegrationTest` uses a fixed past timestamp.
- No automated check that the 10,000 / 50,000-task targets are met; those are measurements recorded by `scripts/run-10k-load.py`, not pass/fail unit tests, because results depend on the host.
- No CI pipeline yet.
- Frontend has lint and type-check only; component tests start with the live-map work (plan Day 13).
