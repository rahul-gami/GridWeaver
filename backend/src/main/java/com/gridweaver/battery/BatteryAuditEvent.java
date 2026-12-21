package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;
import java.time.Instant;

/** Immutable, in-memory audit record for an accepted or rejected battery decision. */
public record BatteryAuditEvent(long sequence, Instant timestamp, String deviceId, BatteryEvent event,
                                DeviceState previousState, DeviceState resultingState, boolean accepted,
                                long stateVersion, String reason) { }
