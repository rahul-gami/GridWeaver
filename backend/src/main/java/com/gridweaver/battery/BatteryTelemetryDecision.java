package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceStateSnapshot;

/** Deterministic telemetry-to-event policy. It never overrides the state machine's transition table. */
public record BatteryTelemetryDecision(BatteryEvent event, String reason) {
    public static BatteryTelemetryDecision evaluate(DeviceStateSnapshot snapshot, BatteryProperties limits) {
        if (snapshot == null || limits == null || snapshot.batteryPercent() == null) {
            throw new IllegalArgumentException("battery snapshot and limits are required");
        }
        if (snapshot.currentState() == DeviceState.FAULT) {
            return null; // Faults require an explicit operator reset.
        }
        if (snapshot.temperatureC() > limits.overTemperatureC()) {
            return new BatteryTelemetryDecision(BatteryEvent.FAULT_DETECTED,
                    "Temperature " + snapshot.temperatureC() + " C exceeded limit " + limits.overTemperatureC() + " C");
        }
        double netKw = snapshot.generationKw() - snapshot.consumptionKw();
        if (snapshot.batteryPercent() >= limits.fullBatteryPercent()
                && snapshot.currentState() == DeviceState.CHARGING) {
            return new BatteryTelemetryDecision(BatteryEvent.GO_IDLE, "Battery reached full threshold");
        }
        if (snapshot.batteryPercent() <= limits.lowBatteryPercent()
                && snapshot.currentState() == DeviceState.DISCHARGING) {
            return new BatteryTelemetryDecision(BatteryEvent.GO_IDLE, "Battery reached low threshold");
        }
        if (netKw >= limits.chargeSurplusKw() && snapshot.batteryPercent() < limits.fullBatteryPercent()
                && snapshot.currentState() != DeviceState.CHARGING) {
            return new BatteryTelemetryDecision(BatteryEvent.START_CHARGING,
                    "Generation surplus " + netKw + " kW meets charge threshold");
        }
        if (netKw <= -limits.dischargeDeficitKw() && snapshot.batteryPercent() > limits.lowBatteryPercent()
                && snapshot.currentState() != DeviceState.DISCHARGING) {
            return new BatteryTelemetryDecision(BatteryEvent.START_DISCHARGING,
                    "Demand deficit " + (-netKw) + " kW meets discharge threshold");
        }
        if ((snapshot.currentState() == DeviceState.CHARGING && netKw < limits.chargeSurplusKw())
                || (snapshot.currentState() == DeviceState.DISCHARGING && netKw > -limits.dischargeDeficitKw())) {
            return new BatteryTelemetryDecision(BatteryEvent.GO_IDLE, "Power balance returned inside dead-band");
        }
        return null;
    }
}
