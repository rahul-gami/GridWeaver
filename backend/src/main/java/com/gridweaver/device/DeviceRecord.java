package com.gridweaver.device;

/**
 * Combined device descriptor and current authoritative status snapshot.
 */
public record DeviceRecord(
        Device device,
        DeviceStateSnapshot status
) {

    public DeviceRecord {
        if (device == null) {
            throw new IllegalArgumentException("device must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (!device.deviceId().equals(status.deviceId())) {
            throw new IllegalArgumentException("deviceId mismatch between device and status");
        }
    }
}
