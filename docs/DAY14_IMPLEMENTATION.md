# GridWeaver — Day 14 Implementation

## Scope

Day 14 focused on reliability, performance optimization, integration testing and real benchmark capture.

## Completed

- Added bounded duplicate `eventId` detection to telemetry ingestion.
- Added safe simulator stop handling and `POST /api/simulator/stop`.
- Added live simulator status to `/api/health`.
- Added `/api/dashboard/summary`, `/api/zones`, and `/api/metrics`.
- Exposed the bounded audit journal size in operational metrics.
- Fixed frontend loading, demo-fallback, retry and stale-selection behavior.
- Made zone summaries derive from live device data instead of hard-coded counts.
- Added unit coverage for simulator stop and duplicate telemetry.
- Executed a real Java 21 benchmark matrix for 10k, 25k and 50k virtual-thread tasks.

## Confirmed fixes

- A `SimulatorRunOutcome` now supports `STOPPED` and no longer blocks subsequent runs.
- Telemetry duplicate delivery is rejected with HTTP 409 instead of applying it repeatedly.
- Health slices no longer require a concrete simulator bean at test-context construction time.
- Frontend stale selection is represented through the derived selected device and no longer uses
  synchronous state mutation in an effect.

## Verification

- Java: Eclipse Temurin `21.0.13.1+2-LTS`
- Backend tests: 90 tests, 0 failures, 0 errors
- Backend package: successful
- Frontend ESLint: passed
- Frontend TypeScript/Vite build: passed
- Live backend startup: successful
- Live frontend startup and `/api` proxy: successful
