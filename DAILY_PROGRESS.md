# GridWeaver — Daily Progress Log

- **Repository:** `https://github.com/rahul-gami/GridWeaver.git`
- **Branch:** `main`
- **Schedule Reference:** [PROJECT_PLAN.md](./PROJECT_PLAN.md)

---

## Summary Log

| Day | Planned Date | Executed Date | Scope | Status | Verification | Commit |
|---|---|---|---|---|---|---|
| 1 | 14 Dec 2026 | 13 Dec 2026 | Workspace audit, Java 21 setup, `PROJECT_PLAN.md`, `DAILY_PROGRESS.md`, backend & frontend workspace init | DONE | `./mvnw test`, `./mvnw package`, `npm run lint`, `npm run build` | `cec59f6` |
| 2 | 15 Dec 2026 | 14 Dec 2026 | Spring Boot skeleton, `/api/health`, `local`/`test` profiles, CORS/UTC/error handling, first backend tests | DONE | `./mvnw --version`, `./mvnw test` (11/11), `./mvnw package` | `e33a5d2` |
| 3 | 16 Dec 2026 | 15 Dec 2026 | Device domain model, thread-safe `DeviceRegistry`, seeded 24 simulated solar/battery devices, `/api/devices` endpoints | DONE | `./mvnw test` (21/21), `./mvnw package` | Recorded in Day 3 report (backfilled Day 4) |

---

## Session Entries

### Day 1 — Workspace Audit, Java 21 Setup, Plan & Project Initialization
- **Planned slot:** 14 December 2026 (executed 13 December 2026 upon user go-ahead)
- **Assigned task:** Repository inspection, Java 21 verification, create `PROJECT_PLAN.md` and `DAILY_PROGRESS.md`, initialize backend and frontend workspaces.
- **Completed:**
  - Audited repository path (`/Users/rahulkumargami/Documents/Project/GridWeaver`), branch (`main`), remote (`origin -> https://github.com/rahul-gami/GridWeaver.git`), and host baseline (`macOS 26.7.3`, `Apple M2`, 8 cores, 8 GB RAM).
  - Installed Homebrew `openjdk@21` (`21.0.13.1`, keg-only) after detecting only Java `25.0.1` (`jdk-25.jdk`) and Homebrew `openjdk` (`27.0.1.0.3`); verified `java -version` and `mvn -version` using `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`.
  - Verified compatibility before pinning: `start.spring.io` offers Spring Boot `4.0.10+`, whereas `spring-statemachine-bom:4.0.2` targets Spring Boot `3.5.x`. Initialized `backend/` directly with `spring-boot-starter-parent:3.5.16` (`java.version=21`), `spring-boot-starter-web`, `spring-boot-starter-validation`, `spring-boot-starter-actuator`, `spring-boot-starter-test`, virtual threads enabled (`spring.threads.virtual.enabled=true`), and Maven Wrapper (`3.3.4`, `only-script`).
  - Initialized `frontend/` via `create-vite` (`react-ts`, ESLint), installed `leaflet` (`^1.9.4`), `react-leaflet` (`^5.0.0`), and `@types/leaflet` (`^1.9.23`), removed boilerplate Vite assets, and added dark command-center design tokens and a Day 1 simulated-environment starter shell.
  - Added `.gitignore`, `.gitattributes`, `.env.example`, `PROJECT_PLAN.md`, and `DAILY_PROGRESS.md`.
- **Verification:**
  - Backend: `./mvnw test` (`Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`) and `./mvnw package` (`BUILD SUCCESS`) with JDK `21.0.13.1`.
  - Frontend: `npm run lint` (0 errors) and `npm run build` (`tsc -b && vite build`, built in 182ms).
- **Open items / notes:**
  - Confirm Infotact mid-project review date, any non-working days, and whether 50,000+ concurrency testing runs solely on this 8 GB Apple M2 host.
- **Next task (Day 2 — 15 Dec):** Spring Boot application skeleton, `/api/health` endpoint, configuration profiles (`local`, `test`), and first backend unit/WebMvc tests.


### Day 2 — Spring Boot Skeleton, Health Endpoint, Profiles & First Backend Tests
- **Planned slot:** 15 December 2026 (executed 14 December 2026)
- **Assigned task:** Spring Boot application skeleton, health endpoint, configuration profiles, Maven Wrapper verification, and first backend tests.
- **Completed:**
  - Added validated `GridWeaverProperties` (`environmentMode`, `cors.allowedOrigins`, `simulator` bounds), restricted `/api/**` `CorsConfig`, and UTC `TimeConfig` (`Clock.systemUTC()`); enabled `@ConfigurationPropertiesScan` on `GridWeaverApplication`.
  - Configured `application.yml` (ISO-8601 UTC dates, virtual threads enabled, safe Actuator `health,info` exposure with `info.env.enabled=false`, loopback `127.0.0.1` default binding), `application-local.yml`, and `application-test.yml`.
  - Implemented `GET /api/health` (`HealthController`, `HealthResponse`) reporting runtime Java 21 status, virtual-thread enablement, `SIMULATED` data mode, active profiles, UTC timestamp, and honest pre-integration component statuses (`kafka: NOT_CONFIGURED`, `websocket: NOT_CONFIGURED`, `simulator: NOT_STARTED`).
  - Implemented standardized `ApiErrorResponse` and `GlobalExceptionHandler` for validation, malformed JSON, type mismatch, `IllegalArgumentException`, and 404 responses.
  - Added `backend/README.md` and unit, WebMvc, and integration tests (`GridWeaverPropertiesTest`, `GlobalExceptionHandlerTest`, `HealthControllerTest`, `HealthEndpointIntegrationTest`, `GridWeaverApplicationTests`).
- **Verification:**
  - `./mvnw --version`: Apache Maven `3.10.0` on Java `21.0.13.1`.
  - `./mvnw test`: `Tests run: 11, Failures: 0, Errors: 0, Skipped: 0` across all 5 test classes.
  - `./mvnw package`: `BUILD SUCCESS` (`Tests run: 11, Failures: 0, Errors: 0, Skipped: 0`).
- **Next task (Day 3 — 16 Dec):** Device domain model, device registry, and seeded simulated solar/battery devices.


### Day 3 — Device Domain Model, Registry & Seeded Simulated Devices
- **Planned slot:** 16 December 2026 (executed 15 December 2026)
- **Assigned task:** Device domain model, device registry, and seeded simulated solar/battery devices.
- **Completed:**
  - Added immutable validated domain types in `com.gridweaver.device`: `DeviceType` (`SOLAR`, `BATTERY`), `DeviceState` (`IDLE`, `CHARGING`, `DISCHARGING`, `FAULT`), `Device`, `DeviceStateSnapshot`, and `DeviceRecord`.
  - Added thread-safe `DeviceRegistry` backed by `ConcurrentHashMap` with atomic snapshot updates, zone/type/state/search filtering, deterministic `deviceId` sorting, and `ResourceNotFoundException` mapped to HTTP `404` in `GlobalExceptionHandler`.
  - Added `SeededDeviceCatalog` controlled by `gridweaver.devices.seed-enabled` (`GridWeaverProperties.DevicesProperties`), seeding 24 deterministic simulated devices (12 `SOLAR`, 12 `BATTERY`) across 4 mock zones (`zone-a` through `zone-d`), including `battery-zone-a-001` and simulated `FAULT` sample `battery-zone-c-003`.
  - Exposed `GET /api/devices` (with optional `zoneId`/`zone`, `type`, `state`, `search` filters) and `GET /api/devices/{deviceId}` via `DeviceController`, returning `SIMULATED` data-mode envelopes with UTC timestamps.
  - Added unit, WebMvc, and integration tests (`DeviceDomainValidationTest`, `DeviceRegistryTest`, `DeviceControllerTest`, `DeviceIntegrationTest`) and updated `backend/README.md`.
- **Verification:**
  - `./mvnw test`: `Tests run: 21, Failures: 0, Errors: 0, Skipped: 0` across 9 test classes.
  - `./mvnw package`: `BUILD SUCCESS` (`Tests run: 21, Failures: 0, Errors: 0, Skipped: 0`).
- **Next task (Day 4 — 17 Dec):** Telemetry DTOs, validation, ingestion service, and API contract draft (`docs/API.md`).
