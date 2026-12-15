package com.gridweaver.device;

import java.time.Instant;

/**
 * Response payload for {@code GET /api/devices/{deviceId}}.
 */
public record DeviceDetailResponse(
        String dataMode,
        Instant timestamp,
        Device device,
        DeviceStateSnapshot status
) {
}
