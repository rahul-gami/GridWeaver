# GridWeaver Battery State Machine

## Purpose

The battery state machine is the authoritative policy for battery operational states. It prevents
invalid transitions and gives fault handling deterministic priority.

## States

| State | Meaning |
| --- | --- |
| `IDLE` | Resting; neither charging nor supplying energy |
| `CHARGING` | Absorbing available surplus generation |
| `DISCHARGING` | Supplying a demand deficit |
| `FAULT` | Fault condition active; normal operation is blocked |

## Events

| Event | Meaning |
| --- | --- |
| `START_CHARGING` | Surplus generation is available and battery capacity permits charging |
| `START_DISCHARGING` | Demand exceeds generation and battery charge permits discharge |
| `GO_IDLE` | Active charging or discharging should stop |
| `FAULT_DETECTED` | A fault condition requires immediate transition to fault |
| `RESET` | Operator explicitly clears a fault |

## Transition policy

- Fault detection has priority from every non-fault state.
- A faulted battery can leave fault only through explicit reset.
- Charging and discharging may switch directly when net power reverses.
- Repeated or unlisted events are rejected without changing state.
- Accepted transitions increment state version and preserve telemetry values.

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> CHARGING: START_CHARGING
    IDLE --> DISCHARGING: START_DISCHARGING
    CHARGING --> IDLE: GO_IDLE
    DISCHARGING --> IDLE: GO_IDLE
    CHARGING --> DISCHARGING: START_DISCHARGING
    DISCHARGING --> CHARGING: START_CHARGING
    IDLE --> FAULT: FAULT_DETECTED
    CHARGING --> FAULT: FAULT_DETECTED
    DISCHARGING --> FAULT: FAULT_DETECTED
    FAULT --> IDLE: RESET
```

## Guard configuration

| Property | Default | Role |
| --- | --- | --- |
| `low-battery-percent` | 10.0 | Stop discharging at or below this level |
| `full-battery-percent` | 95.0 | Stop charging at or above this level |
| `over-temperature-c` | 60.0 | Raise fault above this temperature |
| `charge-surplus-kw` | 0.5 | Minimum surplus for charging |
| `discharge-deficit-kw` | 0.5 | Minimum deficit for discharging |

Invalid configuration prevents application startup.

## Operational boundary

The state machine decides transition legality. The device registry remains authoritative for device
snapshots. Battery telemetry, state reset and audit events are all process-local in the current
development deployment.
