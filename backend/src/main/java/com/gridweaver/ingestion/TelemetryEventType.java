package com.gridweaver.ingestion;

import com.gridweaver.device.DeviceType;

/**
 * Version 1 telemetry categories accepted by the ingestion API.
 */
public enum TelemetryEventType {
    SOLAR_TELEMETRY(DeviceType.SOLAR),
    BATTERY_TELEMETRY(DeviceType.BATTERY);

    private final DeviceType deviceType;

    TelemetryEventType(DeviceType deviceType) {
        this.deviceType = deviceType;
    }

    public DeviceType expectedDeviceType() {
        return deviceType;
    }
}
