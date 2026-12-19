package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;

/**
 * One row of the battery transition table.
 *
 * @param source      state the battery must currently be in
 * @param event       event that triggers the transition
 * @param target      state the battery moves to
 * @param description plain-language meaning, used in documentation and audit messages
 */
public record BatteryTransition(
        DeviceState source,
        BatteryEvent event,
        DeviceState target,
        String description
) {

    public BatteryTransition {
        if (source == null || event == null || target == null) {
            throw new IllegalArgumentException("source, event and target must not be null");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description must not be blank");
        }
    }
}
