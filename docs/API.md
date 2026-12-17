# GridWeaver API Contract

**Status:** Updated through Day 6. All payloads describe the simulated GridWeaver development system; they do not control real electrical infrastructure.

## Conventions

- Base path: `/api`
- Content type: `application/json`
- Timestamps: ISO-8601 UTC instants, for example `2026-12-17T03:05:00Z`
- The backend is the authoritative owner of device state. Browser clients must treat returned state as canonical.
- Successful device and telemetry responses include `dataMode: "SIMULATED"` while the project is running with its default configuration.

### Error response

Validation and request errors use this envelope:

```json
{
  "timestamp": "2026-12-17T03:05:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Request validation failed",
  "path": "/api/telemetry",
  "validationErrors": {
    "generationKw": "must be greater than or equal to 0.0"
  }
}
```

`validationErrors` is empty when the error is not associated with a specific input field.

## Implemented endpoints

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/api/health` | Backend readiness summary, active profiles, simulation mode, and currently configured component statuses. |
| `GET` | `/api/devices` | List registered simulated devices. Supports optional `zoneId` (or `zone`), `type`, `state`, and `search` filters. |
| `GET` | `/api/devices/{deviceId}` | Device metadata and its latest authoritative status and telemetry snapshot. |
| `POST` | `/api/telemetry` | Validate and synchronously apply one version-1 simulated device telemetry update. |
| `POST` | `/api/simulator/start` | Start a bounded virtual-thread workload of simulated telemetry tasks. |
| `GET` | `/api/simulator/status` | Return current run progress or the latest completed workload measurement. |

## POST `/api/telemetry`

The telemetry ingestion path writes telemetry into the in-memory device registry. A direct HTTP ingestion request does not start a simulator workload, publish to Kafka, or transition a battery state. The simulator endpoint added on Day 5 schedules separate synthetic events through this same service.

### Request body (schema version 1)

| Field | Type | Rules |
| --- | --- | --- |
| `eventId` | string | Required, maximum 128 characters; letters, digits, `.`, `_`, `:`, and `-` only. |
| `schemaVersion` | integer | Required; currently `1` only. |
| `deviceId` | string | Required registered device identifier, maximum 128 characters. |
| `zoneId` | string | Required; must match the registered device's zone (case-insensitively). |
| `eventType` | string | Required: `SOLAR_TELEMETRY` or `BATTERY_TELEMETRY`; it must match the registered device type. |
| `occurredAt` | string | Required ISO-8601 UTC instant recorded by the simulated device. |
| `generationKw` | number | Required, from `0` through `100000` kW. |
| `consumptionKw` | number | Required, from `0` through `100000` kW. |
| `batteryPercent` | number | Required for `BATTERY_TELEMETRY`, omitted for `SOLAR_TELEMETRY`; from `0` through `100`. |
| `temperatureC` | number | Required, from `-80` through `150` degrees Celsius. |

Example battery update:

```json
{
  "eventId": "evt-demo-0001",
  "schemaVersion": 1,
  "deviceId": "battery-zone-a-001",
  "zoneId": "zone-a",
  "eventType": "BATTERY_TELEMETRY",
  "occurredAt": "2026-12-17T03:05:00Z",
  "generationKw": 0.0,
  "consumptionKw": 2.4,
  "batteryPercent": 76.2,
  "temperatureC": 29.0
}
```

### Success response - `200 OK`

`processingStatus` is `APPLIED` only after the registry contains the returned telemetry values. `status.currentState`, `status.previousState`, `status.changedAt`, and `status.stateVersion` remain unchanged by telemetry ingestion so that the later Spring State Machine is the sole owner of transitions.

```json
{
  "dataMode": "SIMULATED",
  "processingStatus": "APPLIED",
  "eventId": "evt-demo-0001",
  "deviceId": "battery-zone-a-001",
  "zoneId": "zone-a",
  "eventType": "BATTERY_TELEMETRY",
  "occurredAt": "2026-12-17T03:05:00Z",
  "processedAt": "2026-12-17T03:05:01Z",
  "status": {
    "deviceId": "battery-zone-a-001",
    "currentState": "IDLE",
    "previousState": null,
    "changedAt": "2026-12-15T03:00:00Z",
    "reason": "Simulated initial standby state",
    "stateVersion": 1,
    "generationKw": 0.0,
    "consumptionKw": 2.4,
    "batteryPercent": 76.2,
    "temperatureC": 29.0,
    "lastTelemetryAt": "2026-12-17T03:05:00Z"
  }
}
```

### Rejections - `400 Bad Request` or `404 Not Found`

- Field-level validation failures return `400` with `validationErrors`.
- A mismatched zone, device type/event type, disabled device, or invalid battery percentage combination returns `400` with an actionable `message`.
- An unregistered `deviceId` returns `404`.

The telemetry API intentionally does not claim duplicate-event handling, durable event history, Kafka delivery, or out-of-order reconciliation. Those concerns will be added with the scheduled messaging and state-processing work.

## Other planned contract surface (not implemented yet)

These routes are reserved from the master blueprint and are listed to keep frontend/backend planning synchronized. They are not available in the current application.

| Method | Planned path | Later responsibility |
| --- | --- | --- |
| `GET` | `/api/dashboard/summary` | Current generation, consumption, grid stability, and device totals. |
| `POST` | `/api/simulator/stop` | Stop a running simulation safely. |
| `GET` | `/api/zones` | Zone metrics and balancing status. |
| `GET` | `/api/events` | Paginated event history. |
| `GET` | `/api/metrics` | Dashboard and test operational metrics. |


## Virtual-thread simulator (Day 5–6)

The simulator runs synthetic telemetry through the same `TelemetryIngestionService` used by the HTTP ingestion endpoint. It uses a Java 21 virtual-thread-per-task executor. The workload updates the existing in-memory simulated device registry; it does not create a persistent device per task and does not connect to physical devices or external networks.

### POST `/api/simulator/start`

Request body is optional. If omitted, the configured default task count is used.

```json
{
  "deviceCount": 10000
}
```

`deviceCount` must be at least `1` and must not exceed `gridweaver.simulator.max-device-count` (60,000 in the default configuration; 1,000 in the test profile). A second run while one is already running is rejected with `409 Conflict`.

The initial response is a `SimulatorRunResponse` with `status` set to `RUNNING` (a very small run may finish before the response is serialized).

### GET `/api/simulator/status`

The response includes:

- `status`: `IDLE`, `RUNNING`, `COMPLETED`, or `COMPLETED_WITH_ERRORS`.
- `requestedTasks`, `submittedTasks`, `completedTasks`, and `failedTasks`.
- `startedAt`, `completedAt`, and `durationMs`.
- `throughputTasksPerSecond`, `averageTaskLatencyMs`, and `p95TaskLatencyMs`.
- `javaVersion`, `availableProcessors`, and `maxMemoryBytes`.
- `workloadDescription` and `dataMode`.

Run the repeatable Day 6 10,000-task measurement from the repository root while the local backend is running:

```bash
python3 scripts/run-10k-load.py
```

The script saves the actual API response to `docs/results/simulator-10000-tasks.json`. Performance values must be reported from that generated result, not estimated. See [`PERFORMANCE.md`](./PERFORMANCE.md) for methodology and limitations.
