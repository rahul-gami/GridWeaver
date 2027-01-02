# GridWeaver — Testing Guide

This guide documents the complete project verification scope.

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

A change is only reported as verified after these commands pass on the target development machine.
Environment-dependent blockers are recorded in `DAILY_PROGRESS.md` with their exact cause.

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
| `LatencyHistogramTest` | Unit | Percentile accuracy, exact mean/max, empty and negative inputs, concurrent recording. |
| `SimulatorServiceTest` | Unit | Run lifecycle, counters, peak concurrency, conflict handling and failure recovery. |
| `SimulatorIntegrationTest` | Integration | HTTP workload contract, peak concurrency, conflict handling and validation. |
| `BatteryTransitionTableTest` | Unit | Explicit transition table, fault priority and reset behavior. |
| `DeviceStateSnapshotTransitionTest` | Unit | Versioned state snapshots and immutable telemetry preservation. |
| `BatteryPropertiesTest` | Unit | Guard-threshold defaults and validation. |
| `BatteryStateMachineServiceTest` | Spring integration | State-machine behavior, lifecycle and concurrent evaluation isolation. |
| `BalancingServiceTest` | Unit | Deterministic surplus-to-deficit matching and bounded balancing audit behavior. |

`SimulatorServiceTest` and `LatencyHistogramTest` need no Spring context, so they run in well under a few seconds each. Every simulator integration test waits for its own run to finish because the Spring context (and therefore the single active simulator run) is shared between test classes.

## Test configuration

`backend/src/test/resources/application-test.yml` is the `test` profile: ephemeral port,
`max-device-count: 1000`, `default-device-count: 5`. It lives under `src/test` so it is not
packaged into the application jar.

## Known environment-dependent gaps

- Live Kafka delivery requires Docker and a running broker.
- Load measurements are host-dependent and are retained as benchmark evidence, not CI pass/fail thresholds.
- Frontend automated component tests are not included; lint, TypeScript compilation and Vite build are enforced.
- All operational state is process-local unless the external Kafka/storage deployment is configured.
