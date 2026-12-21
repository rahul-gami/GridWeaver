# GridWeaver — Day 9 to Day 13 Implementation Notes

This delivery extends the supplied Day 8 snapshot. All device coordinates and telemetry remain simulated; no real grid or electrical equipment is connected.

## Day 9 — Telemetry-driven battery guards

- Added `BatteryTelemetryDecision`, a deterministic policy that maps validated battery telemetry to state-machine events.
- Temperature above `gridweaver.battery.over-temperature-c` raises `FAULT_DETECTED` before any energy-flow decision.
- Net surplus at or above `charge-surplus-kw` starts charging when the battery is below the full threshold; net deficit at or above `discharge-deficit-kw` starts discharging when above the low threshold.
- Reaching the configured full/low threshold stops the matching active mode. Returning inside the power dead-band stops active flow. An existing fault is not auto-cleared; it requires the explicit reset endpoint.
- `TelemetryIngestionService` now invokes `BatteryTelemetryService` for battery devices after applying telemetry. The registry's atomic snapshot update remains the state source of truth.
- Added policy tests and Spring integration tests for surplus charging and over-temperature fault behavior.

## Day 10 — State-change audit journal

- Added immutable `BatteryAuditEvent` records and `BatteryAuditService` with monotonically increasing process-local sequence numbers.
- Accepted and rejected transition decisions are recorded with timestamp, device, event, before/after states, acceptance, state version and reason.
- Added `GET /api/events?limit=100` (limit is clamped to 1–500).
- Added `POST /api/devices/{deviceId}/battery/reset` for explicit reset from `FAULT` to `IDLE`.
- The audit journal is deliberately bounded to the latest 2,000 entries and is in-memory only. Durable Kafka/database persistence is still a later milestone; a process restart clears this journal.

## Day 11 — Repeatable load and resource observation

- Added `scripts/run-load-audit.py` to run a sequential load matrix and stop on the first failed run.
- Each trial records the simulator response and captures available Actuator snapshots for JVM memory used, live JVM threads, process CPU usage and system CPU usage before and after the run.
- Exposed the Spring Boot `metrics` Actuator endpoint alongside the already exposed health/info endpoints. No secrets or environment values are exposed by this change.
- These snapshots are observations, not a profiler; they do not replace OS-level sampling or a dedicated benchmark tool.

## Day 12 — 50,000-task audit path

Run on the target developer machine after starting the backend:

```bash
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
# In another terminal, from repository root:
python3 scripts/run-load-audit.py --tasks 10000 25000 50000 --delay-ms 1000
```

- The simulator already accepts up to 60,000 tasks by default; the audit matrix exercises 10k, 25k and 50k sequentially.
- Each completed trial is written to `docs/results/simulator-<tasks>-tasks.json`; the matrix is written to `docs/results/load-audit-matrix.json`.
- **No 50,000-task result is prefilled or claimed in this source package.** The actual outcome depends on the host, JVM and backend process and must be captured on the target Mac. A failed or partial run is still evidence and should be retained with its error details.

## Day 13 — Leaflet live-map foundation

- Replaced the placeholder frontend with a responsive operations dashboard using React, TypeScript, Leaflet and React-Leaflet.
- Added a device map, status-coloured solar/battery markers, zone summaries, device inspector, fleet KPIs, type filter and simulation-only labels.
- The UI polls `GET /api/devices` every 10 seconds and uses backend data when available. If the backend is offline, it clearly switches to seeded preview data and marks the source as `DEMO DATA`.
- Added a Vite `/api` development proxy to `http://127.0.0.1:8080`.
- WebSocket live streaming, clustering, heatmaps and backend-persisted events remain later roadmap items; the Day 13 map is REST-polling based, not a WebSocket implementation.

## Verification boundary

Verified on the developer Mac on 2026-12-21:

- Backend Maven test suite: 88 tests, 0 failures, 0 errors.
- Frontend ESLint: passed.
- TypeScript project build (`tsc -b`): passed.
- Vite production build: passed.
- `git diff --check`: passed.

The official 10k, 25k and 50k load audit has not yet been run and captured on the target host. No benchmark outcome is claimed. Run the documented load-audit command and retain its JSON results before reporting benchmark completion.
