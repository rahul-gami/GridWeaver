# GridWeaver
### Virtual Thread IoT Microgrid State Engine

GridWeaver is a simulated IoT microgrid monitoring and state-engine project built with Java 21, Spring Boot, and React + TypeScript. It models distributed solar-generation and home-battery devices, accepts validated telemetry, and provides a configurable Java virtual-thread workload simulator.

> **Simulation boundary:** All devices, readings, and workloads are simulated. GridWeaver does not connect to or control real electrical infrastructure.

## Project Goal

The long-term goal is to build a microgrid state engine that can process concurrent device telemetry, evaluate battery state transitions, publish events through Apache Kafka, calculate regional energy balancing, and stream authoritative state to a React + Leaflet operations dashboard.

The roadmap describes future capabilities; the implementation status below is limited to code present in this repository.

## Progress Through Day 8

| Day | Focus | Current status |
|---|---|---|
| 1 | Repository audit, Java 21 setup, backend/frontend initialization, project plan | Implemented; original log records successful checks |
| 2 | Spring Boot foundation, health API, profiles, error handling and tests | Implemented; original log records 11 passing tests |
| 3 | Device domain, thread-safe registry, 24 seeded devices and device APIs | Implemented; original log records 21 passing tests |
| 4 | Telemetry DTO validation, ingestion service and API contract | Implemented and committed; test run to be confirmed on the developer machine |
| 5 | Explicit virtual-thread-per-task executor, configurable workload endpoint and small concurrency test | Implemented and committed; test run to be confirmed on the developer machine |
| 6 | 10,000-task load-run workflow, measurement response and Week 1 notes | Implemented; actual 10,000-task measurement must be run on the target Mac |
| 7 | Stabilization: peak-concurrency measurement, run-lifecycle fixes, bounded latency histogram, hardened load script, docs and Week 1 checkpoint | Prepared; `./mvnw test` and the 10,000-task measurement still to be run on the developer machine |
| 8 | Battery state model and Spring State Machine configuration: explicit transition table, factory-based machine, validated guard thresholds | Implemented; `./mvnw test` on the developer machine still to confirm (first run downloads Spring State Machine 4.0.2) |

See [`DAILY_PROGRESS.md`](./DAILY_PROGRESS.md), [`PROJECT_PLAN.md`](./PROJECT_PLAN.md), [`docs/WEEK1_CHECKPOINT.md`](./docs/WEEK1_CHECKPOINT.md), [`docs/STATE_MACHINE.md`](./docs/STATE_MACHINE.md) and [`docs/PERFORMANCE.md`](./docs/PERFORMANCE.md).

## Implemented Backend APIs

Base path: `/api`

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/health` | Backend health, Java runtime, virtual-thread configuration and component readiness |
| GET | `/api/devices` | List simulated devices; supports zone, type, state and search filters |
| GET | `/api/devices/{deviceId}` | Device metadata and latest authoritative snapshot |
| POST | `/api/telemetry` | Validate and apply one simulated solar/battery telemetry event |
| POST | `/api/simulator/start` | Start a bounded virtual-thread telemetry workload; optional `deviceCount` and `simulatedIoDelayMs` |
| GET | `/api/simulator/status` | Read run progress or the final measurement: counters, throughput, latency percentiles, **peak concurrent tasks** |

The simulator uses the same telemetry validation and in-memory registry update path as `POST /api/telemetry`. Each workload task is executed by a Java virtual thread and applies one synthetic telemetry event to one of the registered simulated devices. It does not perform real network or device I/O.

## Technology Stack

**Backend:** Java 21, Spring Boot 3.5.16, Spring Web, Validation, Actuator, Maven Wrapper, JUnit 5.

**Frontend foundation:** React 19, TypeScript, Vite, Leaflet, React-Leaflet, ESLint.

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
│   └── run-10k-load.py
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
python3 scripts/run-10k-load.py --tasks 50000            # the Day 12 audit attempt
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

- Battery state machine with guarded `CHARGING`, `DISCHARGING`, `IDLE`, and `FAULT` transitions.
- Kafka event publishing/consumption with versioned messages and duplicate handling.
- React + Leaflet live microgrid map and device explorer.
- WebSocket live updates and reconnect indicators.
- Regional surplus/deficit balancing and simulated energy heatmaps.
- Event Center, integration/resilience testing, and final project documentation.

## Project Information

- **Organization:** Infotact Solutions
- **Track:** Java Development Internship
- **Repository:** https://github.com/rahul-gami/GridWeaver
- **Primary branch:** `main`

---

*Progress summary updated for Day 8. Test and 10,000-task measurement status is explicitly recorded in the daily log and performance notes.*
