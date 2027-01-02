# GridWeaver Backend

Java 21 + Spring Boot (`3.5.16`) backend for the GridWeaver virtual-thread IoT microgrid state engine.

## Prerequisites

- **Java 21** (`openjdk@21` via Homebrew: `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`)
- **Maven Wrapper** (`./mvnw`)

## Profiles

- `local` (`application-local.yml`): binds `127.0.0.1:${SERVER_PORT:8080}`, enables local dashboard CORS (`http://localhost:5173`, `http://127.0.0.1:5173`), virtual threads enabled.
- `test` (`src/test/resources/application-test.yml`): ephemeral port `0`, bounded simulator limits for fast automated tests. It is a test-only resource and is not packaged into the application jar.

## Commands

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./mvnw --version
./mvnw test
./mvnw package
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

## Implemented Endpoints

- `GET /api/health` — Application health, Java runtime, virtual-thread status, active profiles, and component readiness (`SIMULATED` mode).
- `GET /actuator/health` — Spring Boot Actuator health probe (`health,info` exposed only).
- `GET /api/devices` — List seeded/registered simulated devices with optional `zoneId` (or `zone`), `type`, `state`, and `search` filters.
- `GET /api/devices/{deviceId}` — Fetch device metadata and latest backend-owned status snapshot.
- `POST /api/telemetry` — Validate and synchronously apply a version-1 simulated solar or battery telemetry update.
- `POST /api/simulator/start` — Start a bounded virtual-thread workload of simulated telemetry events; optional `deviceCount` and `simulatedIoDelayMs`. Returns `409` while another run is active.
- `GET /api/simulator/status` — Read simulator progress and measurements: counters, throughput, average/p95/p99/max latency and `peakConcurrentTasks`. A run ends as `COMPLETED`, `COMPLETED_WITH_ERRORS` or `FAILED`.

See [`../docs/API.md`](../docs/API.md) and [`../docs/PERFORMANCE.md`](../docs/PERFORMANCE.md) for contracts, measurement steps, and limitations.

## Battery state machine

Battery transitions are defined by an explicit table (`BatteryTransitionTable`) and enforced by a
Spring State Machine built from it. See [`docs/STATE_MACHINE.md`](../docs/STATE_MACHINE.md).
Guard thresholds are configured under `gridweaver.battery.*` in `application.yml`. Validated battery
telemetry is evaluated against those thresholds and accepted transitions update authoritative state.
