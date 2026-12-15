package com.gridweaver.device;

import java.time.Instant;

/**
 * Immutable core metadata for a simulated solar or battery device.
 */
public record Device(
        String deviceId,
        DeviceType deviceType,
        String zoneId,
        double latitude,
        double longitude,
        boolean enabled,
        Instant createdAt
) {

    public Device {
        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException("deviceId must not be blank");
        }
        if (deviceType == null) {
            throw new IllegalArgumentException("deviceType must not be null");
        }
        if (zoneId == null || zoneId.isBlank()) {
            throw new IllegalArgumentException("zoneId must not be blank");
        }
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException("latitude must be between -90 and 90");
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("longitude must be between -180 and 180");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
        deviceId = deviceId.trim();
        zoneId = zoneId.trim();
    }
}
