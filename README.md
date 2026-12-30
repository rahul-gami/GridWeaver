# GridWeaver
### Virtual Thread IoT Microgrid State Engine

GridWeaver is a simulated IoT microgrid monitoring and state-engine project built with Java 21, Spring Boot, and React + TypeScript. It models distributed solar-generation and home-battery devices, accepts validated telemetry, and provides a configurable Java virtual-thread workload simulator.

> **Simulation boundary:** All devices, readings, and workloads are simulated. GridWeaver does not connect to or control real electrical infrastructure.

## Project Goal

The long-term goal is to build a microgrid state engine that can process concurrent device telemetry, evaluate battery state transitions, publish events through Apache Kafka, calculate regional energy balancing, and stream authoritative state to a React + Leaflet operations dashboard.

The roadmap describes future capabilities; the implementation status below is limited to code present in this repository.

## Progress Through Day 20

| Day | Focus | Current status |
|---|---|---|
| 1 | Repository audit, Java 21 setup, backend/frontend initialization, project plan | Implemented; original log records successful checks |
| 2 | Spring Boot foundation, health API, profiles, error handling and tests | Implemented; original log records 11 passing tests |
| 3 | Device domain, thread-safe registry, 24 seeded devices and device APIs | Implemented; original log records 21 passing tests |
| 4 | Telemetry DTO validation, ingestion service and API contract | Implemented and committed; test run to be confirmed on the developer machine |
| 5 | Explicit virtual-thread-per-task executor, configurable workload endpoint and small concurrency test | Implemented and committed; test run to be confirmed on the developer machine |
| 6 | 10,000-task load-run workflow, measurement response and Week 1 notes | Implemented; actual 10,000-task measurement must be run on the target Mac |
| 7 | Stabilization: peak-concurrency measurement, run-lifecycle fixes, bounded latency histogram, hardened load script, docs and Week 1 checkpoint | Prepared; `./mvnw test` and the 10,000-task measurement still to be run on the developer machine |
| 8 | Battery state model and Spring State Machine configuration: explicit transition table, factory-based machine, validated guard thresholds | Implemented; full Maven test verification pending |
| 9 | Telemetry-driven battery guard rules, thermal fault priority and explicit reset | Implemented; tests added, full Maven run pending |
| 10 | Bounded battery transition audit journal and event/reset APIs | Implemented; process-local journal (not durable) |
| 11 | Repeatable load matrix and Actuator resource snapshots | Harness implemented; target-host measurements pending |
| 12 | 10k/25k/50k virtual-thread audit path | Harness implemented; official 50k run pending |
| 13 | React + Leaflet GIS map, status markers, zones, device inspector and REST polling | Implemented; frontend lint/build pending |
| 14 | Reliability, performance optimization, integration testing and benchmark hardening | Implemented; Java 21 10k/25k/50k matrix executed |
| 15 | Final stabilization, REST verification, security review and professional documentation | Implemented; full verification complete |
| 16 | Kafka local infrastructure and broker configuration | Implemented; Docker live broker verification pending |
| 17 | Versioned Kafka telemetry topic and producer configuration | Implemented; live broker send pending |
| 18 | Kafka consumer pipeline, stale/duplicate handling and dead-letter recovery | Implemented; backend tests pass |
| 19 | STOMP/WebSocket gateway and live dashboard updates | Implemented; reconnect and live device topics added |
| 20 | Dashboard KPI refresh and searchable Device Explorer | Implemented; lint/build passed |

See [`DAILY_PROGRESS.md`](./DAILY_PROGRESS.md), [`PROJECT_PLAN.md`](./PROJECT_PLAN.md), [`docs/WEEK1_CHECKPOINT.md`](./docs/WEEK1_CHECKPOINT.md), [`docs/STATE_MACHINE.md`](./docs/STATE_MACHINE.md) and [`docs/PERFORMANCE.md`](./docs/PERFORMANCE.md).

## Implemented Backend APIs

Base path: `/api`

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/health` | Backend health, Java runtime, virtual-thread configuration and component readiness |
| GET | `/api/devices` | List simulated devices; supports zone, type, state and search filters |
| GET | `/api/devices/{deviceId}` | Device metadata and latest authoritative snapshot |
| POST | `/api/devices/{deviceId}/battery/reset` | Explicitly reset a battery from `FAULT` to `IDLE` |
| GET | `/api/events?limit=100` | Recent battery transition decisions (bounded in-memory audit journal) |
| POST | `/api/telemetry` | Validate and apply one simulated solar/battery telemetry event |
| POST | `/api/simulator/start` | Start a bounded virtual-thread telemetry workload; optional `deviceCount` and `simulatedIoDelayMs` |
| POST | `/api/simulator/stop` | Stop the active simulator workload safely |
| GET | `/api/simulator/status` | Read run progress or the final measurement: counters, throughput, latency percentiles, **peak concurrent tasks** |
| GET | `/api/dashboard/summary` | Registered device, zone, state, generation and consumption summary |
| GET | `/api/zones` | Deterministic per-zone generation, consumption and surplus/deficit metrics |
| GET | `/api/metrics` | Operational snapshot including simulator state, audit count and JVM details |

The simulator uses the same telemetry validation and in-memory registry update path as `POST /api/telemetry`. Each workload task is executed by a Java virtual thread and applies one synthetic telemetry event to one of the registered simulated devices. It does not perform real network or device I/O.

## Technology Stack

**Backend:** Java 21, Spring Boot 3.5.16, Spring Web, Validation, Actuator, Maven Wrapper, JUnit 5.

**Frontend:** React 19, TypeScript, Vite, Leaflet, React-Leaflet, ESLint; responsive device-map dashboard with backend polling and clearly labelled demo fallback.

**Planned infrastructure:** Apache Kafka, Spring State Machine, Spring WebSocket/STOMP, Docker Compose.

## Repository Structure

```text
GridWeaver/
├── backend/
│   ├── src/main/java/com/gridweaver/
│   │   ├── common/
│   │   ├── config/
│   │   ├── device/
│   │   ├── ingestion/
│   │   └── simulator/
│   ├── src/main/resources/
│   ├── src/test/
│   ├── mvnw
│   └── pom.xml
├── frontend/
├── docs/
│   ├── API.md
│   ├── PERFORMANCE.md
│   ├── STATE_MACHINE.md
│   ├── TESTING.md
│   ├── WEEK1_CHECKPOINT.md
│   └── results/
├── scripts/
│   ├── run-10k-load.py
│   └── run-load-audit.py
├── PROJECT_PLAN.md
├── DAILY_PROGRESS.md
└── README.md
```

## Prerequisites

- Java 21
- Node.js and npm
- Git

## Run Locally

### Backend

```bash
cd backend
./mvnw test
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

The backend listens on `http://127.0.0.1:8080` by default.

### Frontend

In a second terminal:

```bash
cd frontend
npm install
npm run dev
```

### Run the 10,000-task measurement

Keep the backend running with the `local` profile, then from the repository root:

```bash
python3 scripts/run-10k-load.py
```

The script checks the backend, starts a 10,000-task run (each task waits 1000 ms so the tasks genuinely overlap), polls until completion (with an overall timeout), prints the measured response and writes it, together with the run parameters and client host details, to `docs/results/simulator-10000-tasks.json`. Other workloads:

```bash
python3 scripts/run-10k-load.py --tasks 5000 --delay-ms 0
python3 scripts/run-10k-load.py --tasks 50000            # single Day 12 audit attempt
python3 scripts/run-load-audit.py --tasks 10000 25000 50000 --delay-ms 1000
python3 scripts/run-10k-load.py --help
```

The configured maximum is 60,000 tasks in the default configuration. Test profile limits are lower. The script exits non-zero unless the run is `COMPLETED` with zero failed tasks.

## Verification Commands

```bash
cd backend
./mvnw test
./mvnw package

cd ../frontend
npm run lint
npm run build
```

A workload result is not a benchmark claim until the script has completed successfully on the target machine and its JSON output has been retained. See [`docs/TESTING.md`](./docs/TESTING.md) for the test inventory and known gaps.

## Planned Roadmap

- Live broker delivery verification and end-to-end Kafka integration.
- WebSocket live updates and reconnect indicators.
- WebSocket live updates and reconnect indicators.
- Regional surplus/deficit balancing and simulated energy heatmaps.
- Event Center, integration/resilience testing, and final project documentation.

## Project Information

- **Organization:** Infotact Solutions
- **Track:** Java Development Internship
- **Repository:** https://github.com/rahul-gami/GridWeaver
- **Primary branch:** `main`

---

*Progress summary updated through Day 13. Backend/frontend verification and target-host performance measurements are explicitly marked pending where not executed.*


## Day 9–13 delivery

See [`docs/DAY9-13_IMPLEMENTATION.md`](./docs/DAY9-13_IMPLEMENTATION.md) for the implementation details, commands and verification boundaries. The Day 13 map polls the REST API; WebSocket live streaming, heatmaps, Kafka persistence and regional balancing are later milestones.

## Operational Architecture and Verification Guide

### 1. Backend Architecture
- The backend is built using Java and Spring Boot.
- Spring Boot provides the application and REST API infrastructure.
- Maven manages backend dependencies and build operations.
- Java virtual threads support concurrent task execution.
- The device registry manages simulated microgrid devices.
- Device information is exposed through REST endpoints.
- Battery operations follow an explicit state-machine model.
- Telemetry data is processed through the backend services.
- Validation is applied to incoming telemetry requests.
- Backend tests help verify application behaviour.

### 2. Battery and Device Management
- Each simulated device maintains its own device information.
- Battery states include IDLE, CHARGING, DISCHARGING and FAULT.
- Battery transitions are evaluated through defined rules.
- Fault conditions receive priority over normal operations.
- Battery reset operations use an explicit API request.
- Telemetry decisions consider configured battery conditions.
- Accepted and rejected events can be recorded.
- The battery audit journal is process-local and bounded.
- The in-memory audit journal does not survive application restarts.
- Device status can be inspected through the REST API.

### 3. Telemetry and Event Processing
- Telemetry ingestion is handled by backend services.
- Incoming telemetry follows a defined request structure.
- Kafka infrastructure is included in the project architecture.
- Telemetry events use a versioned event approach.
- Kafka producer and consumer components support event processing.
- Duplicate and stale event handling is part of the consumer pipeline.
- Dead-letter recovery is included in the documented event workflow.
- WebSocket and STOMP support live dashboard communication.
- Live updates depend on the required backend infrastructure being available.
- Integration testing should verify the complete event-processing pipeline.

### 4. Frontend Dashboard
- The frontend uses React and TypeScript.
- Vite provides the frontend development and build environment.
- Leaflet is used for geographical device visualisation.
- React-Leaflet connects map functionality with React components.
- The dashboard presents simulated microgrid device information.
- Device markers represent their geographical positions.
- Zone information helps organise devices.
- The Device Explorer supports device discovery.
- Dashboard components display relevant operational information.
- Frontend validation includes linting and production builds.

### 5. Performance and Reliability
- The project includes a repeatable simulator load-audit script.
- The load audit supports 10,000, 25,000 and 50,000 task configurations.
- Performance measurements depend on the machine running the audit.
- Benchmark JSON files preserve recorded execution results.
- JVM memory information can be collected through Actuator.
- Thread and CPU metrics support runtime observation.
- Reliability testing should include concurrent device operations.
- Recovery behaviour should be checked after service interruptions.
- Repeated requests should not create inconsistent device states.
- Performance claims must be supported by retained benchmark results.

### 6. Build, Testing and Delivery
- Run backend tests before considering a backend change complete.
- Run frontend lint checks after frontend modifications.
- Run TypeScript validation to detect type errors.
- Run the Vite production build to verify frontend compilation.
- Verify important REST endpoints after integration changes.
- Test Kafka using a running broker before claiming live delivery.
- Verify WebSocket updates with an actual connected dashboard.
- Review application logs for unexpected errors.
- Check configuration files for accidental secret exposure.
- Keep project documentation aligned with the actual implementation.


## Monitoring, Deployment and System Operations

### 7. Monitoring and Observability
- Spring Boot Actuator provides application monitoring endpoints.
- Health information helps identify application availability.
- JVM metrics provide runtime memory information.
- Thread metrics help observe concurrent execution.
- CPU metrics provide information about processor utilisation.
- Simulator responses include execution statistics.
- Latency measurements help evaluate task performance.
- Operational metrics support dashboard monitoring.
- Application logs help identify unexpected behaviour.
- Monitoring results should be reviewed during performance testing.

### 8. REST API Usage
- REST endpoints provide access to device information.
- Health endpoints support application availability checks.
- Device endpoints expose registered device records.
- Telemetry endpoints accept validated telemetry requests.
- Battery reset endpoints handle explicit reset operations.
- Event endpoints expose available battery audit records.
- Simulator endpoints control simulated workload execution.
- Dashboard endpoints provide aggregated operational information.
- Zone endpoints expose geographical zone information.
- API responses should be validated during integration testing.

### 9. Local Development and Deployment
- Java 21 is the intended backend runtime.
- Maven Wrapper provides consistent Maven execution.
- Node.js and npm are required for frontend development.
- Install frontend dependencies using npm install.
- Start the backend using the Maven Wrapper.
- Start the frontend using the Vite development server.
- Docker Compose provides local infrastructure configuration.
- Kafka-dependent features require an available Kafka broker.
- Environment-specific settings should remain outside source code.
- Production deployment requires environment-specific configuration.

### 10. Reliability and Error Handling
- Incoming requests should be validated before processing.
- Invalid requests should return meaningful error responses.
- Missing devices should be handled through defined exceptions.
- Stale telemetry should not silently overwrite newer device information.
- Battery transition rules protect valid device states.
- Concurrent operations should preserve consistent device information.
- Simulator execution should report completed and failed tasks.
- Kafka failures should be handled through configured error handling.
- WebSocket clients should support connection recovery.
- Integration tests should cover important failure scenarios.

### 11. Project Limitations and Scope
- GridWeaver currently represents a simulated microgrid environment.
- It does not directly control physical electrical infrastructure.
- Simulated telemetry does not represent certified sensor measurements.
- Benchmark results depend on the execution environment.
- In-memory device information is not equivalent to durable storage.
- Process-local audit records can be lost after restart.
- Kafka functionality requires external broker availability.
- Live dashboard updates require an active WebSocket connection.
- Production readiness requires additional operational validation.
- Future improvements should preserve existing tested behaviour.

### 12. Development Guidelines
- Keep backend and frontend API contracts synchronised.
- Add automated tests when introducing new functionality.
- Maintain clear separation between application components.
- Avoid committing credentials or private configuration.
- Update documentation whenever implementation behaviour changes.
- Retain genuine benchmark results for performance comparisons.
- Review build output before creating a release.
- Verify important features after every major integration.
- Keep the main branch in a buildable state.
- Document known limitations and unfinished work clearly.