# GridWeaver — Battery State Machine (Day 8)

**Requirement:** R2 — Spring State Machine battery states. **Status:** model, transition table and Spring State Machine configuration are in place (Day 8). Guard rules, event derivation from telemetry and audit records follow on Days 9 and 10. The machine is not yet connected to the telemetry path.

## States

The battery uses the shared `DeviceState` values:

| State | Meaning |
| --- | --- |
| `IDLE` | Resting; neither charging nor supplying energy. Initial state. |
| `CHARGING` | Absorbing surplus generation. |
| `DISCHARGING` | Supplying a demand deficit. |
| `FAULT` | A fault condition is active. Only an explicit reset can leave this state. |

## Events

| Event | Meaning |
| --- | --- |
| `START_CHARGING` | Surplus generation is available and the battery has room to charge. |
| `START_DISCHARGING` | Demand exceeds generation and the battery has energy to supply. |
| `GO_IDLE` | Charging or discharging should stop. |
| `FAULT_DETECTED` | A fault, for example over-temperature, was detected. Highest priority. |
| `RESET` | An operator explicitly clears a fault. |

## Transition table

This table is the single source of truth. It lives in code as `BatteryTransitionTable`; the Spring State Machine is generated from it and the tests assert that the running machine behaves exactly like it. Any (state, event) pair not listed is rejected and leaves the state unchanged.

| # | From | Event | To | Why |
| --- | --- | --- | --- | --- |
| 1 | `IDLE` | `START_CHARGING` | `CHARGING` | Surplus generation, battery can charge. |
| 2 | `IDLE` | `START_DISCHARGING` | `DISCHARGING` | Demand deficit, battery can supply. |
| 3 | `IDLE` | `FAULT_DETECTED` | `FAULT` | Fault while idle. |
| 4 | `CHARGING` | `GO_IDLE` | `IDLE` | Charging stops, for example battery full. |
| 5 | `CHARGING` | `START_DISCHARGING` | `DISCHARGING` | Surplus became a deficit. |
| 6 | `CHARGING` | `FAULT_DETECTED` | `FAULT` | Fault while charging. |
| 7 | `DISCHARGING` | `GO_IDLE` | `IDLE` | Discharging stops, for example battery low. |
| 8 | `DISCHARGING` | `START_CHARGING` | `CHARGING` | Deficit became a surplus. |
| 9 | `DISCHARGING` | `FAULT_DETECTED` | `FAULT` | Fault while discharging. |
| 10 | `FAULT` | `RESET` | `IDLE` | Operator clears the fault. |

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

### Rules encoded by the table

- **Fault priority.** `FAULT_DETECTED` is accepted from every non-fault state.
- **Explicit reset.** A faulted battery accepts only `RESET`, and `RESET` returns it to `IDLE`. It cannot start charging or discharging directly from a fault. `RESET` is rejected in any other state.
- **Direct reversal.** Charging and discharging switch directly, because surplus can become deficit between two telemetry readings.
- **No self-transitions.** An event that repeats the current state (for example `START_CHARGING` while charging) is rejected rather than counted as a change.

## How the pieces fit

| Class | Role |
| --- | --- |
| `BatteryEvent`, `BatteryTransition`, `BatteryTransitionTable` | The event vocabulary and the explicit table. Pure Java, no Spring. |
| `BatteryStateMachineConfig` | Registers a Spring State Machine **factory** (`@EnableStateMachineFactory`) whose states and transitions are generated from the table. |
| `BatteryStateMachineService` | `evaluate(snapshot, event, time, reason)`: creates a machine, restores it to the battery's current state, sends the event, reads the result, stops the machine. Returns a `BatteryTransitionResult` with a new versioned snapshot when accepted, or the unchanged snapshot when rejected. |
| `DeviceStateSnapshot.withTransition(...)` | Builds the new snapshot: previous state, change time, reason, `stateVersion + 1`; telemetry is preserved. |
| `BatteryProperties` | Validated guard thresholds (`gridweaver.battery.*`), defined now and used by the guards on Day 9. |

The device registry stays the authoritative store of device state. The state machine only decides whether a transition is legal; it holds no per-device data between calls, so evaluations are independent and safe to run on many virtual threads at once.

## Configurable thresholds (`gridweaver.battery.*`)

| Property | Default | Unit | Used on Day 9 to |
| --- | --- | --- | --- |
| `low-battery-percent` | 10.0 | % | stop discharging at or below this charge |
| `full-battery-percent` | 95.0 | % | stop charging at or above this charge |
| `over-temperature-c` | 60.0 | °C | raise `FAULT_DETECTED` above this temperature |
| `charge-surplus-kw` | 0.5 | kW | require at least this surplus before charging |
| `discharge-deficit-kw` | 0.5 | kW | require at least this deficit before discharging |

Validation: percentages must be 0 to 100, `low-battery-percent` must be below `full-battery-percent`, power thresholds cannot be negative, and the temperature limit must lie between -50 and 150 °C. The application refuses to start with invalid values.

## Known limitations and next steps

- **Not wired to telemetry yet.** Telemetry updates still leave state-machine-owned fields untouched. Day 9 adds the guards that decide which event a telemetry reading should raise; Day 10 publishes transition events and audit records.
- **One machine per evaluation.** This keeps evaluations isolated and simple, but creating a machine for every event has a cost. It is measured under load on Days 11 and 12 before the machine is placed on the 10,000/50,000-task path; if it is too expensive, evaluation will be batched or the machine pooled, with the transition table unchanged.
- **Solar devices** have no state machine. Only batteries use it.
