package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceStateSnapshot;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;

class BatteryTelemetryDecisionTest {
    private static final Instant NOW = Instant.parse("2026-12-22T00:00:00Z");
    private final BatteryProperties limits = BatteryProperties.defaults();

    @Test void temperatureFaultHasHighestPriority() {
        var decision = BatteryTelemetryDecision.evaluate(snapshot(DeviceState.CHARGING, 70, 2, 0, 61), limits);
        assertThat(decision.event()).isEqualTo(BatteryEvent.FAULT_DETECTED);
    }
    @Test void surplusStartsCharging() {
        var decision = BatteryTelemetryDecision.evaluate(snapshot(DeviceState.IDLE, 70, 3, 1, 25), limits);
        assertThat(decision.event()).isEqualTo(BatteryEvent.START_CHARGING);
    }
    @Test void deficitStartsDischarging() {
        var decision = BatteryTelemetryDecision.evaluate(snapshot(DeviceState.IDLE, 70, 0, 3, 25), limits);
        assertThat(decision.event()).isEqualTo(BatteryEvent.START_DISCHARGING);
    }
    @Test void fullBatteryStopsCharging() {
        var decision = BatteryTelemetryDecision.evaluate(snapshot(DeviceState.CHARGING, 95, 5, 1, 25), limits);
        assertThat(decision.event()).isEqualTo(BatteryEvent.GO_IDLE);
    }
    @Test void lowBatteryStopsDischarging() {
        var decision = BatteryTelemetryDecision.evaluate(snapshot(DeviceState.DISCHARGING, 10, 0, 5, 25), limits);
        assertThat(decision.event()).isEqualTo(BatteryEvent.GO_IDLE);
    }
    @Test void faultRequiresExplicitReset() {
        assertThat(BatteryTelemetryDecision.evaluate(snapshot(DeviceState.FAULT, 70, 5, 0, 25), limits)).isNull();
    }
    @Test void balancedPowerStopsActiveFlow() {
        var decision = BatteryTelemetryDecision.evaluate(snapshot(DeviceState.CHARGING, 70, 1.1, 1, 25), limits);
        assertThat(decision.event()).isEqualTo(BatteryEvent.GO_IDLE);
    }
    private static DeviceStateSnapshot snapshot(DeviceState state, double percent, double generation,
                                                 double consumption, double temp) {
        return new DeviceStateSnapshot("battery-test-01", state, null, NOW, "test", 1, generation,
                consumption, percent, temp, NOW);
    }
}
