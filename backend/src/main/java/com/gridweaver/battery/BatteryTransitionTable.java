package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;

import java.util.List;
import java.util.Optional;

import static com.gridweaver.battery.BatteryEvent.FAULT_DETECTED;
import static com.gridweaver.battery.BatteryEvent.GO_IDLE;
import static com.gridweaver.battery.BatteryEvent.RESET;
import static com.gridweaver.battery.BatteryEvent.START_CHARGING;
import static com.gridweaver.battery.BatteryEvent.START_DISCHARGING;
import static com.gridweaver.device.DeviceState.CHARGING;
import static com.gridweaver.device.DeviceState.DISCHARGING;
import static com.gridweaver.device.DeviceState.FAULT;
import static com.gridweaver.device.DeviceState.IDLE;

/**
 * The single, explicit source of truth for which battery transitions are allowed.
 *
 * <p>The Spring State Machine configuration is built from this table, so the documentation, the tests and the
 * running state machine cannot drift apart. Any (state, event) pair that is not listed here is rejected.</p>
 *
 * <p>Rules encoded by the table:</p>
 * <ul>
 *   <li><b>Fault priority:</b> {@code FAULT_DETECTED} is accepted from every non-fault state.</li>
 *   <li><b>Explicit reset:</b> a battery in {@code FAULT} accepts only {@code RESET}, which returns it to
 *       {@code IDLE}. Charging or discharging cannot start directly from a fault.</li>
 *   <li><b>Direct reversal:</b> charging and discharging may switch directly, because surplus can turn into
 *       deficit between two telemetry readings.</li>
 *   <li>Repeating the current state's own event (for example {@code START_CHARGING} while charging) is not a
 *       transition and is rejected.</li>
 * </ul>
 */
public final class BatteryTransitionTable {

    private static final List<BatteryTransition> TRANSITIONS = List.of(
            new BatteryTransition(IDLE, START_CHARGING, CHARGING,
                    "Idle battery begins charging from surplus generation"),
            new BatteryTransition(IDLE, START_DISCHARGING, DISCHARGING,
                    "Idle battery begins supplying a demand deficit"),
            new BatteryTransition(IDLE, FAULT_DETECTED, FAULT,
                    "Fault detected while idle"),

            new BatteryTransition(CHARGING, GO_IDLE, IDLE,
                    "Charging stops, for example because the battery is full"),
            new BatteryTransition(CHARGING, START_DISCHARGING, DISCHARGING,
                    "Surplus turned into a deficit; switch directly from charging to discharging"),
            new BatteryTransition(CHARGING, FAULT_DETECTED, FAULT,
                    "Fault detected while charging"),

            new BatteryTransition(DISCHARGING, GO_IDLE, IDLE,
                    "Discharging stops, for example because the battery is low"),
            new BatteryTransition(DISCHARGING, START_CHARGING, CHARGING,
                    "Deficit turned into a surplus; switch directly from discharging to charging"),
            new BatteryTransition(DISCHARGING, FAULT_DETECTED, FAULT,
                    "Fault detected while discharging"),

            new BatteryTransition(FAULT, RESET, IDLE,
                    "Operator clears the fault; the battery returns to idle")
    );

    private BatteryTransitionTable() {
    }

    /** All allowed transitions, in a stable order. The list is immutable. */
    public static List<BatteryTransition> all() {
        return TRANSITIONS;
    }

    /** Returns the target state, or empty when the event is not accepted in the given state. */
    public static Optional<DeviceState> targetFor(DeviceState source, BatteryEvent event) {
        if (source == null || event == null) {
            throw new IllegalArgumentException("source and event must not be null");
        }
        return TRANSITIONS.stream()
                .filter(transition -> transition.source() == source && transition.event() == event)
                .map(BatteryTransition::target)
                .findFirst();
    }
}
