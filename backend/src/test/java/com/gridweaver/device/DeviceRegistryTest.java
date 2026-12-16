package com.gridweaver.device;

import com.gridweaver.common.ResourceNotFoundException;
import com.gridweaver.config.GridWeaverProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeviceRegistryTest {

    private static final Instant FIXED_TIME = Instant.parse("2026-12-15T03:00:00Z");

    private DeviceRegistry registry;
    private SeededDeviceCatalog catalog;

    @BeforeEach
    void setUp() {
        registry = new DeviceRegistry();
        GridWeaverProperties properties = new GridWeaverProperties(
                "SIMULATED",
                null,
                null,
                new GridWeaverProperties.DevicesProperties(true)
        );
        catalog = new SeededDeviceCatalog(registry, properties, Clock.fixed(FIXED_TIME, ZoneOffset.UTC));
    }

    @Test
    void seedsTwentyFourSimulatedDevicesIdempotentlyAcrossFourZones() {
        int firstCount = catalog.seedDefaults();
        int secondCount = catalog.seedDefaults();

        assertThat(firstCount).isEqualTo(24);
        assertThat(secondCount).isEqualTo(24);
        assertThat(registry.countByZone()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "zone-a", 6L,
                "zone-b", 6L,
                "zone-c", 6L,
                "zone-d", 6L
        ));
        assertThat(registry.findAll(null, DeviceType.SOLAR, null, null)).hasSize(12);
        assertThat(registry.findAll(null, DeviceType.BATTERY, null, null)).hasSize(12);
        assertThat(registry.countByState().get(DeviceState.FAULT)).isEqualTo(1L);
    }

    @Test
    void filtersByZoneTypeStateAndSearchSortedByDeviceId() {
        catalog.seedDefaults();

        List<DeviceRecord> zoneACharging = registry.findAll("ZONE-A", DeviceType.BATTERY, DeviceState.CHARGING, null);
        assertThat(zoneACharging)
                .extracting(r -> r.device().deviceId())
                .containsExactly("battery-zone-a-002", "battery-zone-a-003");

        List<DeviceRecord> searched = registry.findAll(null, null, null, "zone-c-003");
        assertThat(searched)
                .extracting(r -> r.device().deviceId())
                .containsExactly("battery-zone-c-003", "solar-zone-c-003");
    }

    @Test
    void rejectsDuplicateRegisterAndUpdatesSnapshotAtomically() {
        Device device = new Device("battery-test-1", DeviceType.BATTERY, "zone-a", 13.0, 77.5, true, FIXED_TIME);
        DeviceStateSnapshot initial = new DeviceStateSnapshot(
                "battery-test-1", DeviceState.IDLE, null, FIXED_TIME, "Initial", 1L, 0.0, 1.0, 70.0, 28.0, FIXED_TIME);

        registry.register(device, initial);
        assertThatThrownBy(() -> registry.register(device, initial))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already registered");

        DeviceRecord updated = registry.updateSnapshot("battery-test-1", current -> new DeviceStateSnapshot(
                current.deviceId(),
                DeviceState.DISCHARGING,
                current.currentState(),
                FIXED_TIME.plusSeconds(10),
                "Simulated deficit dispatch",
                current.stateVersion() + 1,
                3.5,
                0.2,
                69.5,
                29.0,
                FIXED_TIME.plusSeconds(10)
        ));

        assertThat(updated.status().currentState()).isEqualTo(DeviceState.DISCHARGING);
        assertThat(updated.status().previousState()).isEqualTo(DeviceState.IDLE);
        assertThat(updated.status().stateVersion()).isEqualTo(2L);
    }

    @Test
    void throwsResourceNotFoundForMissingDevice() {
        assertThatThrownBy(() -> registry.getById("missing-device"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("missing-device");
    }
}
