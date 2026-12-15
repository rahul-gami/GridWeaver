package com.gridweaver.device;

import java.time.Instant;
import java.util.List;

/**
 * Response payload for {@code GET /api/devices}.
 */
public record DeviceListResponse(
        String dataMode,
        int total,
        Instant timestamp,
        List<DeviceRecord> devices
) {
}
