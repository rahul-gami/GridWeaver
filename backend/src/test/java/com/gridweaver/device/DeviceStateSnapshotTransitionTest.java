package com.gridweaver.device;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeviceStateSnapshotTransitionTest {

    private static final Instant SEEDED_AT = Instant.parse("2026-12-18T03:00:00Z");
    private static final Instant CHANGED_AT = Instant.parse("2026-12-18T03:05:00Z");

    private DeviceStateSnapshot idleBattery() {
        return new DeviceStateSnapshot("battery-zone-a-001", DeviceState.IDLE, null, SEEDED_AT,
                "Initial standby", 1L, 0.0, 1.2, 78.5, 28.4, SEEDED_AT);
    }

    @Test
    void recordsPreviousStateTimeReasonAndIncrementsTheVersion() {
        DeviceStateSnapshot charging = idleBattery()
                .withTransition(DeviceState.CHARGING, CHANGED_AT, "Surplus generation");

        assertThat(charging.currentState()).isEqualTo(DeviceState.CHARGING);
        assertThat(charging.previousState()).isEqualTo(DeviceState.IDLE);
        assertThat(charging.changedAt()).isEqualTo(CHANGED_AT);
        assertThat(charging.reason()).isEqualTo("Surplus generation");
        assertThat(charging.stateVersion()).isEqualTo(2L);
    }

    @Test
    void preservesTheLatestTelemetry() {
        DeviceStateSnapshot before = idleBattery();
        DeviceStateSnapshot after = before.withTransition(DeviceState.FAULT, CHANGED_AT, "Over-temperature");

        assertThat(after.generationKw()).isEqualTo(before.generationKw());
        assertThat(after.consumptionKw()).isEqualTo(before.consumptionKw());
        assertThat(after.batteryPercent()).isEqualTo(before.batteryPercent());
        assertThat(after.temperatureC()).isEqualTo(before.temperatureC());
        assertThat(after.lastTelemetryAt()).isEqualTo(before.lastTelemetryAt());
    }

    @Test
    void leavesTheOriginalSnapshotUnchanged() {
        DeviceStateSnapshot before = idleBattery();
        before.withTransition(DeviceState.CHARGING, CHANGED_AT, "Surplus generation");

        assertThat(before.currentState()).isEqualTo(DeviceState.IDLE);
        assertThat(before.stateVersion()).isEqualTo(1L);
    }

    @Test
    void chainsPreviousStatesAcrossSeveralTransitions() {
        DeviceStateSnapshot snapshot = idleBattery()
                .withTransition(DeviceState.CHARGING, CHANGED_AT, "Surplus")
                .withTransition(DeviceState.DISCHARGING, CHANGED_AT.plusSeconds(60), "Deficit");

        assertThat(snapshot.currentState()).isEqualTo(DeviceState.DISCHARGING);
        assertThat(snapshot.previousState()).isEqualTo(DeviceState.CHARGING);
        assertThat(snapshot.stateVersion()).isEqualTo(3L);
    }

    @Test
    void rejectsMissingArguments() {
        DeviceStateSnapshot snapshot = idleBattery();

        assertThatThrownBy(() -> snapshot.withTransition(null, CHANGED_AT, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> snapshot.withTransition(DeviceState.CHARGING, null, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> snapshot.withTransition(DeviceState.CHARGING, CHANGED_AT, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
