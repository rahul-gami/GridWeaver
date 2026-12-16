package com.gridweaver.ingestion;

import com.gridweaver.device.DeviceStateSnapshot;

import java.time.Instant;

/**
 * Authoritative result of applying one validated simulated telemetry payload.
 */
public record TelemetryIngestionResponse(
        String dataMode,
        String processingStatus,
        String eventId,
        String deviceId,
        String zoneId,
        TelemetryEventType eventType,
        Instant occurredAt,
        Instant processedAt,
        DeviceStateSnapshot status
) {
}
