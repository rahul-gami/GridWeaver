package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceStateSnapshot;

/**
 * Outcome of asking the battery state machine to handle one event.
 *
 * @param accepted true when the event caused a state change
 * @param from     state before the event
 * @param to       state after the event (equal to {@code from} when the event was rejected)
 * @param event    the event that was evaluated
 * @param snapshot the resulting snapshot: a new version when accepted, the unchanged input when rejected
 * @param message  short human-readable explanation, suitable for an audit record
 */
public record BatteryTransitionResult(
        boolean accepted,
        DeviceState from,
        DeviceState to,
        BatteryEvent event,
        DeviceStateSnapshot snapshot,
        String message
) {
}
