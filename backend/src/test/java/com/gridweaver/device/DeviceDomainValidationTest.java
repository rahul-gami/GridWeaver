package com.gridweaver.device;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeviceDomainValidationTest {

    private static final Instant NOW = Instant.parse("2026-12-15T03:00:00Z");

    @Test
    void trimsIdentifiersAndAllowsValidDeviceAndSnapshot() {
        Device device = new Device(
                "  battery-zone-a-001 ",
                DeviceType.BATTERY,
                " zone-a ",
                13.0160,
                77.5750,
                true,
                NOW
        );
        DeviceStateSnapshot snapshot = new DeviceStateSnapshot(
                "battery-zone-a-001",
                DeviceState.IDLE,
                null,
                NOW,
                "Initial standby",
                1L,
                0.0,
                1.2,
                78.5,
                28.4,
                NOW
        );
        DeviceRecord record = new DeviceRecord(device, snapshot);

        assertThat(record.device().deviceId()).isEqualTo("battery-zone-a-001");
        assertThat(record.device().zoneId()).isEqualTo("zone-a");
        assertThat(record.status().batteryPercent()).isEqualTo(78.5);
    }

    @Test
    void rejectsInvalidCoordinatesAndBlankIdentifiers() {
        assertThatThrownBy(() -> new Device(" ", DeviceType.SOLAR, "zone-a", 12.9, 77.5, true, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("deviceId");

        assertThatThrownBy(() -> new Device("solar-1", DeviceType.SOLAR, "zone-a", 95.0, 77.5, true, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("latitude");

        assertThatThrownBy(() -> new Device("solar-1", DeviceType.SOLAR, "zone-a", 12.9, -181.0, true, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("longitude");
    }

    @Test
    void rejectsInvalidSnapshotRangesAndDeviceIdMismatch() {
        assertThatThrownBy(() -> new DeviceStateSnapshot(
                "battery-1", DeviceState.IDLE, null, NOW, "ok", 1L, -0.1, 0.5, 50.0, 25.0, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("generationKw");

        assertThatThrownBy(() -> new DeviceStateSnapshot(
                "battery-1", DeviceState.IDLE, null, NOW, "ok", 1L, 0.0, 0.5, 105.0, 25.0, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("batteryPercent");

        Device device = new Device("battery-1", DeviceType.BATTERY, "zone-a", 12.9, 77.5, true, NOW);
        DeviceStateSnapshot otherSnapshot = new DeviceStateSnapshot(
                "battery-2", DeviceState.IDLE, null, NOW, "ok", 1L, 0.0, 0.5, 50.0, 25.0, NOW);

        assertThatThrownBy(() -> new DeviceRecord(device, otherSnapshot))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mismatch");
    }
}
