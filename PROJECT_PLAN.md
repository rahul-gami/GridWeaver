# GridWeaver — Master Project Plan

- **Project:** GridWeaver — Virtual Thread IoT Microgrid State Engine
- **Author / Intern:** Rahul Kumar Gami (Associate L1 Intern, Java Development — Infotact)
- **Repository:** `https://github.com/rahulkumargami/GridWeaver.git` (Branch: `main`)
- **Development Window:** 14 December 2026 – 8 January 2027 (Feature Freeze)
- **Buffer & Final Delivery:** 9 January 2027 – 14 January 2027 (Official Project End Date)
- **Mid-Project Review:** Target window after Week 2 (exact company date pending confirmation from Infotact)

---

## 1. Scope & Guiding Rules

GridWeaver is a **simulated** software monitoring and control platform for a distributed energy microgrid. It models solar-generation and home-battery nodes, ingests concurrent telemetry via **Java 21 Virtual Threads**, buffers events through **Apache Kafka**, evaluates battery transitions via **Spring State Machine**, computes deterministic regional balancing across simulated zones, and streams authoritative backend state updates over **WebSocket** to a **React + TypeScript + Leaflet** GIS operations dashboard.

- **Simulation boundary:** All device readings, storm scenarios, battery transitions, and energy transfers are simulated. Do not connect to or control real electrical infrastructure.
- **Source of truth:** The backend owns all battery states and transition rules; the frontend reconciles display caches against authoritative server updates.
- **Verification standard:** A feature is complete only when implemented, exercised, verified with tests/builds, and documented.

---

## 2. Verified Technology Stack

| Layer | Technology / Version | Compatibility & Notes |
|---|---|---|
| Language & Concurrency | **Java 21** (OpenJDK 21 via Homebrew `openjdk@21`) | Virtual Threads (`spring.threads.virtual.enabled=true` & virtual-thread-per-task executor) |
| Backend Framework | **Spring Boot 3.5.x** (`3.5.16`) | Verified compatible with Java 21 and Spring State Machine `4.0.x` (Spring Framework 6.2.x) |
| State Engine | **Spring State Machine `4.0.2`** (`spring-statemachine-bom`) | Selected over Spring Boot 4.x because open-source Spring Statemachine 4.x targets Spring Boot 3.x |
| Build Tool | **Maven + Maven Wrapper (`./mvnw`)** | Reproducible builds under `backend/` |
| Event Broker | **Apache Kafka** (Spring for Apache Kafka + local Docker Compose) | Topic decoupling, versioned events, idempotent/retry/DLQ handling |
| Realtime Gateway | **Spring WebSocket / STOMP** | Live browser state & event streaming with reconnect status |
| Frontend | **React + TypeScript + Vite + Leaflet (`react-leaflet`)** | Dark command-center GIS dashboard under `frontend/` |
| Infrastructure | **Docker & Docker Compose** under `infra/` | Local Kafka broker setup |

---

## 3. Requirements Traceability Matrix

| ID | Requirement | Target Implementation & Acceptance Evidence |
|---|---|---|
| **R1** | Java 21 Virtual Thread ingestion | Configurable simulator + ingestion API using Java 21 virtual threads; demonstrate >= 10,000 simulated concurrent connections/tasks in Week 1 with measured results. |
| **R2** | Spring State Machine battery states | Support `CHARGING`, `DISCHARGING`, `IDLE`, and `FAULT`; explicit transition table, configurable guard thresholds, fault priority, explicit reset, and transition audit logging. |
| **R3** | Kafka event broker | Produce and consume versioned telemetry/device/state events (`gridweaver.telemetry`, `gridweaver.device-events`, `gridweaver.state-changes`) with duplicate handling and error logging. |
| **R4** | GIS dashboard (React + Leaflet) | Dark command-center UI with zone boundaries, device markers, status styling, clustering/performance strategy, filters, and detail drawer. |
| **R5** | WebSocket live updates | Live browser updates without manual refresh; visible connection/reconnect status and stale/simulated data indicators. |
| **R6** | 50,000+ virtual-thread audit | Repeatable load-test mode with machine specs, Java version, workload config, duration, throughput, latency, success/error counts, and honest bottleneck analysis. |
| **R7** | Energy heatmaps | Simulated high-generation and high-consumption heatmap overlay with clear units (`kW` / `kWh`), legend, and time range. |
| **R8** | Regional balancing | Deterministic surplus/deficit calculation across named zones with configurable transfer limits and decision/rejection audit log. |
| **R9** | Event log | Event Center showing UTC-to-local timestamps, severity, zone/device, event type, previous/new state, processing status, filters, and pagination/virtualization. |
| **R10** | Documentation & delivery | `README.md`, `ARCHITECTURE.md`, `API.md`, `TESTING.md`, `PERFORMANCE.md`, `DEMO_SCRIPT.md`, tests, project report, and presentation outline. |

---

## 4. Repository Structure

```text
GridWeaver/
├── backend/
│   ├── src/main/java/com/gridweaver/
│   │   ├── config/
│   │   ├── device/
│   │   ├── ingestion/
│   │   ├── messaging/
│   │   ├── state/
│   │   ├── balancing/
│   │   ├── websocket/
│   │   ├── dashboard/
│   │   └── common/
│   ├── src/main/resources/
│   └── src/test/
├── frontend/
│   ├── src/
│   │   ├── app/
│   │   ├── components/
│   │   ├── features/
│   │   ├── pages/
│   │   ├── services/
│   │   ├── hooks/
│   │   ├── types/
│   │   └── styles/
│   └── package.json
├── infra/
│   └── docker-compose.yml
├── docs/
│   ├── ARCHITECTURE.md
│   ├── API.md
│   ├── TESTING.md
│   ├── PERFORMANCE.md
│   └── DEMO_SCRIPT.md
├── PROJECT_PLAN.md
├── DAILY_PROGRESS.md
├── README.md
├── .gitignore
└── .env.example
```

---

## 5. Daily Execution Schedule (14 Dec 2026 – 8 Jan 2027)

*Protocol: One bounded task per session; verify tests/build, commit and push to `main`, update `DAILY_PROGRESS.md`, and stop until explicitly instructed with `Continue GridWeaver`.*

| Day | Target Date | Daily Focus & Expected Outcome |
|---|---|---|
| 1 | 14 Dec | Repository inspection, Java 21 verification, create `PROJECT_PLAN.md` and `DAILY_PROGRESS.md`, initialize backend and frontend workspaces. |
| 2 | 15 Dec | Spring Boot application skeleton, health endpoint, configuration profiles, Maven Wrapper verification, and first backend tests. |
| 3 | 16 Dec | Device domain model, device registry, and seeded simulated solar/battery devices. |
| 4 | 17 Dec | Telemetry DTOs, validation, ingestion service, and API contract draft (`docs/API.md`). |
| 5 | 18 Dec | Virtual-thread execution configuration and configurable simulator; small-scale concurrency proof. |
| 6 | 19 Dec | 10,000 simulated device workload, measurement output, and Week 1 technical notes. |
| 7 | 20 Dec | Stabilization, bug fixes, documentation, and Week 1 checkpoint. |
| 8 | 21 Dec | Battery state model and Spring State Machine configuration. |
| 9 | 22 Dec | Transition guards, charging/discharging/idle/fault rules, and unit tests. |
| 10 | 23 Dec | State transition event publishing and audit/event records. |
| 11 | 24 Dec | Concurrency/load harness improvements, resource measurement, and repeatability. |
| 12 | 25 Dec | 50,000+ virtual-thread audit attempt; record actual results and limitations (adjust date if non-working). |
| 13 | 26 Dec | Frontend live-map foundation, Leaflet setup, mock zones, and device markers. |
| 14 | 27 Dec | Connect map to backend/device state; mid-project review preparation and demo rehearsal. |
| 15 | 28 Dec | Planning window for mid-project review; confirm actual date with Infotact and address findings. |
| 16 | 29 Dec | Kafka local infrastructure (`infra/docker-compose.yml`) and producer configuration; verify broker connection. |
| 17 | 30 Dec | Telemetry topic, versioned event serialization, and producer tests. |
| 18 | 31 Dec | Kafka consumer and processing pipeline; error handling and duplicate-event behavior. |
| 19 | 1 Jan | WebSocket gateway and live browser updates; reconnect/status handling. |
| 20 | 2 Jan | Dashboard KPIs, Device Explorer, and state filters connected to backend data. |
| 21 | 3 Jan | Analytics charts and generation/consumption trends with clear units. |
| 22 | 4 Jan | Heatmap overlay and legend for simulated high-generation/high-consumption zones. |
| 23 | 5 Jan | Regional balancing calculation and deterministic scenario tests. |
| 24 | 6 Jan | Event Center, event filters, scenario controls, and end-to-end flow. |
| 25 | 7 Jan | Integration, resilience, frontend polish, accessibility, and performance checks. |
| 26 | 8 Jan | Feature freeze target: full regression, docs (`README.md`, `ARCHITECTURE.md`, `API.md`, `TESTING.md`, `PERFORMANCE.md`, `DEMO_SCRIPT.md`), and final audit. |
| Buffer | 9–14 Jan | Defect fixes, review feedback, reproducibility check, project report, presentation, final demo, and submission. |

---

## 6. Definition of Done

A task is **DONE** only when:
1. Intended functionality is implemented (not merely scaffolded).
2. Relevant backend/frontend unit/integration tests pass (or any blocked test is recorded with exact cause).
3. Build, typecheck, and lint checks pass for changed modules.
4. No secrets, credentials, private data, or local build artifacts are staged/committed.
5. UI states (loading, empty, error, success) and simulated-data labels are present where applicable.
6. API contracts and frontend TypeScript types stay synchronized.
7. Changes are documented, committed to `main`, pushed to `origin/main` (or exact blocker reported), and recorded in `DAILY_PROGRESS.md`.
