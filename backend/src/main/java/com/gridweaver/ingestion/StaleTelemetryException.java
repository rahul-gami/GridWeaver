package com.gridweaver.ingestion;

import java.time.Instant;

/** Indicates that a telemetry event arrived after a newer event for the same device. */
public class StaleTelemetryException extends IllegalArgumentException {
    public StaleTelemetryException(String eventId, String deviceId, Instant occurredAt, Instant latestOccurredAt) {
        super("Stale telemetry eventId: " + eventId
                + " deviceId=" + deviceId
                + " occurredAt=" + occurredAt
                + " latestOccurredAt=" + latestOccurredAt);
    }
}
