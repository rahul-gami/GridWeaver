# GridWeaver Project Plan

## 1. Project overview

GridWeaver is a simulated microgrid operations platform that demonstrates:

- Java 21 virtual-thread telemetry ingestion
- Authoritative in-memory device state
- Battery state-machine decisions and fault handling
- Versioned Kafka event integration
- Live STOMP/WebSocket updates
- React, TypeScript and Leaflet operational visualization
- Regional heatmap, balancing and event operations

The system is a software demonstration and local-development product. It does not connect to,
control or provide authority over real electrical infrastructure.

## 2. Product objectives

| Objective | Required outcome |
| --- | --- |
| Concurrent ingestion | Process bounded simulated telemetry on Java 21 virtual threads |
| Device authority | Keep backend device and battery state authoritative |
| Operational visibility | Expose health, fleet, zone, trend, heatmap and event views |
| State safety | Enforce explicit battery transitions and fault/reset rules |
| Event integration | Support versioned Kafka telemetry and recovery handling |
| Real-time operations | Publish and consume live device updates through STOMP |
| Reliability | Surface validation, conflict, failure and empty/error states |
| Evidence-based delivery | Retain tests, builds, API checks and host-aware load results |

## 3. Functional scope

### Backend

- Spring Boot REST API and validated configuration
- Thread-safe 24-device simulated registry
- Telemetry DTO validation and stale/duplicate handling
- Virtual-thread simulator and bounded workload lifecycle
- Battery state machine, guard thresholds, reset and audit
- Dashboard, zone, heatmap, balancing and operational metrics APIs
- Kafka producer/consumer configuration
- STOMP/WebSocket device update gateway

### Frontend

- Responsive dark operations dashboard
- Leaflet GIS map with zone and device state markers
- KPI cards, analytics trends and kW units
- Device Explorer with type/state/search filtering
- Heatmap, regional balancing and Event Center views
- Loading, retry, fallback and simulated-data indicators

### Operations and documentation

- Maven and npm build procedures
- Local Kafka Docker Compose configuration
- API, architecture, testing, performance and demo documentation
- Load-audit result artifacts and host/runtime metadata

## 4. Architecture and data boundaries

- The backend owns authoritative device snapshots and battery transitions.
- The frontend reconciles display state against REST and live update data.
- Kafka is an integration boundary and is not used as the primary durable database.
- Device state, deduplication and audit journals are process-local in the current deployment.
- External broker and browser runtime behavior must be verified in the target environment.

## 5. Workstreams and completion criteria

| Workstream | Completion criterion |
| --- | --- |
| Core backend | APIs compile, start and pass automated tests |
| State engine | Transition table and guard policy are tested |
| Messaging | Producer/consumer configuration exists and live delivery is verified with a broker |
| Dashboard | Frontend lint, type check and production build pass |
| Operations views | Heatmap, balancing and Event Center consume backend contracts |
| Performance | Load evidence includes status, failures, concurrency, latency and host metadata |
| Documentation | API, architecture, testing, performance and demo procedures match current behavior |

## 6. Quality gates

Before a release or merge:

1. Run backend automated tests and Maven package.
2. Run frontend lint, TypeScript check and production build.
3. Run API smoke checks for changed contracts.
4. Verify external integrations where required infrastructure is available.
5. Update API types and documentation with behavior changes.
6. Record any environment-dependent limitation explicitly.
7. Review configuration for secrets and unsafe defaults.

## 7. Production hardening backlog

The following items are required before a production claim:

- Durable database-backed device and event history
- Authentication, authorization and tenant-aware access control
- TLS, network policy and broker credential management
- Managed Kafka deployment and topic/retention policies
- Observability dashboards, alerts and distributed tracing
- CI/CD, infrastructure-as-code and environment promotion
- Disaster recovery, backup and restore procedures
- Target-host performance and resilience testing

## 8. Current acceptance status

Core local-development features and verification are complete. Live broker, live browser,
durable persistence and production-hardening requirements remain environment-dependent or
future deployment work.
