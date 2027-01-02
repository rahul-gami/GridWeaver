# GridWeaver API Contract

**Status:** Current project API reference. All payloads describe the simulated GridWeaver system; they do not control real electrical infrastructure.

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
| `POST` | `/api/simulator/stop` | Stop the active simulator workload safely. |
| `GET` | `/api/dashboard/summary` | Return fleet, state, zone, generation and consumption summary. |
| `GET` | `/api/zones` | Return deterministic zone-level surplus and deficit metrics. |
| `GET` | `/api/metrics` | Return operational simulator and audit metrics. |
| `GET` | `/api/dashboard/heatmap` | Return simulated zone heatmap intensities in kW. |
| `GET` | `/api/balancing` | Calculate deterministic regional balancing decisions. |
| `GET` | `/api/balancing/decisions` | Return recent balancing audit decisions. |
| `GET` | `/api/events/center` | Return filterable Event Center records. |

## POST `/api/telemetry`

The telemetry ingestion path writes telemetry into the in-memory device registry. Direct HTTP ingestion and simulator tasks both use this service. Battery telemetry is evaluated by the telemetry guard policy and may transition a battery state through the Spring State Machine. It does not publish to Kafka or persist state durably.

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

The telemetry API rejects duplicate `eventId` values while they remain in the bounded process-local deduplication window (10,000 most recent events). Durable event history, Kafka delivery and out-of-order reconciliation remain deferred to the messaging/storage phases.

## Kafka telemetry messaging

Kafka messaging is disabled by default. Enable the Spring Kafka producer with:

```bash
cd backend
KAFKA_ENABLED=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Start the local broker from the repository root:

```bash
docker compose -f infra/docker-compose.yml up -d
docker compose -f infra/docker-compose.yml ps
docker compose -f infra/docker-compose.yml logs kafka-init
```

The version-1 `TelemetryIngestionRequest` is serialized with JSON to `gridweaver.telemetry`. `deviceId` is the Kafka message key for stable per-device partitioning. The producer uses acknowledged writes and retry configuration. Publishing is added after synchronous registry application; an asynchronous broker failure is logged and does not roll back the authoritative in-memory update.

## Heatmap, balancing and Event Center

`GET /api/dashboard/heatmap` returns one record per zone with generation, consumption,
intensity and `LOW`, `MEDIUM`, or `HIGH` level. `GET /api/balancing` performs deterministic
surplus-to-deficit matching, using `gridweaver.balancing.default-transfer-limit-kw` and
`minimum-surplus-kw`. Decisions are advisory in the simulated system and are not physical control.

`GET /api/events/center?severity=CRITICAL&zoneId=zone-a&limit=100` returns bounded
newest-first event records. Supported severities are `INFO`, `WARNING`, and `CRITICAL`.
The same endpoint supports `eventType` filtering.


## Virtual-thread simulator

The simulator runs synthetic telemetry through the same `TelemetryIngestionService` used by the HTTP ingestion endpoint. It uses a Java 21 virtual-thread-per-task executor. The workload updates the existing in-memory simulated device registry; it does not create a persistent device per task and does not connect to physical devices or external networks.

Only one run can be active at a time. A run always ends in exactly one final status, even when a task throws an `Error` or the executor refuses work, so a broken run can never keep the simulator locked.

### POST `/api/simulator/start`

The request body is optional. Every field is optional; omitted fields use the defaults shown.

```json
{
  "deviceCount": 10000,
  "simulatedIoDelayMs": 1000
}
```

| Field | Type | Default | Rules |
| --- | --- | --- | --- |
| `deviceCount` | integer | `gridweaver.simulator.default-device-count` (25) | 1 to 60,000, and not above `gridweaver.simulator.max-device-count` (60,000 in the default configuration, 1,000 in the test profile). One virtual-thread task is started per count. |
| `simulatedIoDelayMs` | integer | `1` | 0 to 5,000. How long each task waits before applying its event. Use a longer delay (for example 1000) when you want the tasks to genuinely overlap, so `peakConcurrentTasks` demonstrates real concurrency. |

The initial response is a `SimulatorRunResponse` with `status` set to `RUNNING` (a very small run may finish before the response is serialized).

| HTTP status | When |
| --- | --- |
| `200 OK` | The run was accepted. |
| `400 Bad Request` | A field is out of range, `deviceCount` exceeds the configured maximum, or the JSON is malformed. |
| `409 Conflict` | A run is already `RUNNING`, or no simulated devices are registered (device seeding is disabled). |
| `500 Internal Server Error` | The run could not be scheduled on the executor (a server-side fault, not a client conflict). |

### GET `/api/simulator/status`

Returns the current run, or the most recent finished run. Before the first run, `status` is `IDLE`.

| Field | Meaning |
| --- | --- |
| `status` | `IDLE`, `RUNNING`, `COMPLETED`, `COMPLETED_WITH_ERRORS` (some tasks failed validation), or `FAILED` (the run itself broke; see `errorMessage`). |
| `requestedTasks`, `submittedTasks`, `completedTasks`, `failedTasks` | Task counters. |
| `peakConcurrentTasks` | Highest number of tasks executing at the same moment during the run. This is the evidence for the concurrency claim. |
| `simulatedIoDelayMs` | The per-task delay that was used. |
| `startedAt`, `completedAt`, `durationMs` | Timing. `completedAt` is `null` while `RUNNING`. |
| `throughputTasksPerSecond` | Completed tasks divided by duration. |
| `averageTaskLatencyMs`, `p95TaskLatencyMs`, `p99TaskLatencyMs`, `maxTaskLatencyMs` | Per-task latency including the simulated delay. Average and maximum are exact; p95 and p99 come from a fixed-memory histogram and are accurate to about 3% (they never under-report). |
| `javaVersion`, `availableProcessors`, `maxMemoryBytes` | Host details needed to interpret the numbers. |
| `errorMessage` | Set only when `status` is `FAILED`. |
| `workloadDescription`, `dataMode` | Plain-language workload summary and `SIMULATED` marker. |

`status`, `completedAt` and `errorMessage` are read together from one immutable snapshot, so a client never sees a finished timestamp next to a `RUNNING` status.

Run the repeatable measurement from the repository root while the local backend is running:

```bash
python3 scripts/run-10k-load.py                          # 10,000 tasks, 1000 ms delay
python3 scripts/run-10k-load.py --tasks 50000
python3 scripts/run-10k-load.py --tasks 5000 --delay-ms 0
```

The script saves the actual API response, the parameters and the client host details to `docs/results/simulator-<tasks>-tasks.json`. Performance values must be reported from that generated result, not estimated. See [`PERFORMANCE.md`](./PERFORMANCE.md) for methodology and limitations.


## Battery guard decisions and audit events

Validated battery telemetry is first applied to the backend registry, then evaluated against `gridweaver.battery.*` thresholds. The state machine remains authoritative; the telemetry policy only selects an event.

- Temperature strictly above `over-temperature-c` requests `FAULT_DETECTED` (fault priority).
- Net generation surplus at or above `charge-surplus-kw` requests `START_CHARGING` while battery percentage is below `full-battery-percent`.
- Net demand deficit at or above `discharge-deficit-kw` requests `START_DISCHARGING` while battery percentage is above `low-battery-percent`.
- Full/low limits stop the matching active mode; a power balance inside the configured dead-band stops active flow.
- `FAULT` is never automatically cleared by normal telemetry.

### POST `/api/devices/{deviceId}/battery/reset`

Explicit operator reset. Accepted only while the device state is `FAULT`; the state machine moves it to `IDLE`, increments `stateVersion` and writes an audit record. A reset attempted outside `FAULT` is rejected.

### GET `/api/events?limit=100`

Returns newest-first `BatteryAuditEvent` records. `limit` is clamped to 1–500. Each record contains `sequence`, `timestamp`, `deviceId`, `event`, `previousState`, `resultingState`, `accepted`, `stateVersion` and `reason`. The in-memory journal retains at most 2,000 records and is cleared on backend restart. It is not a durable event store.
