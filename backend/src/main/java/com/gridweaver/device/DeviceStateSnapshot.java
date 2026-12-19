package com.gridweaver.device;

import java.time.Instant;

/**
 * Latest backend-owned operational state and validated simulated telemetry for a device.
 */
public record DeviceStateSnapshot(
        String deviceId,
        DeviceState currentState,
        DeviceState previousState,
        Instant changedAt,
        String reason,
        long stateVersion,
        double generationKw,
        double consumptionKw,
        Double batteryPercent,
        double temperatureC,
        Instant lastTelemetryAt
) {

    public DeviceStateSnapshot {
        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException("deviceId must not be blank");
        }
        if (currentState == null) {
            throw new IllegalArgumentException("currentState must not be null");
        }
        if (changedAt == null) {
            throw new IllegalArgumentException("changedAt must not be null");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }
        if (stateVersion < 0) {
            throw new IllegalArgumentException("stateVersion must be non-negative");
        }
        if (!Double.isFinite(generationKw) || generationKw < 0.0) {
            throw new IllegalArgumentException("generationKw must be finite and non-negative");
        }
        if (!Double.isFinite(consumptionKw) || consumptionKw < 0.0) {
            throw new IllegalArgumentException("consumptionKw must be finite and non-negative");
        }
        if (batteryPercent != null
                && (!Double.isFinite(batteryPercent) || batteryPercent < 0.0 || batteryPercent > 100.0)) {
            throw new IllegalArgumentException("batteryPercent must be between 0 and 100");
        }
        if (!Double.isFinite(temperatureC)) {
            throw new IllegalArgumentException("temperatureC must be finite");
        }
        if (lastTelemetryAt == null) {
            throw new IllegalArgumentException("lastTelemetryAt must not be null");
        }
        deviceId = deviceId.trim();
        reason = reason.trim();
    }

    /**
     * Returns a snapshot for an accepted state transition: the current state becomes the previous state, the
     * state version increases by one, and the latest telemetry is preserved.
     */
    public DeviceStateSnapshot withTransition(DeviceState newState, Instant transitionedAt, String transitionReason) {
        if (newState == null) {
            throw new IllegalArgumentException("newState must not be null");
        }
        if (transitionedAt == null) {
            throw new IllegalArgumentException("transitionedAt must not be null");
        }
        return new DeviceStateSnapshot(
                deviceId,
                newState,
                currentState,
                transitionedAt,
                transitionReason,
                stateVersion + 1,
                generationKw,
                consumptionKw,
                batteryPercent,
                temperatureC,
                lastTelemetryAt
        );
    }

    /**
     * Returns a snapshot with fresh telemetry while preserving the state-machine-owned fields.
     */
    public DeviceStateSnapshot withTelemetry(
            Instant occurredAt,
            double generationKw,
            double consumptionKw,
            Double batteryPercent,
            double temperatureC
    ) {
        return new DeviceStateSnapshot(
                deviceId,
                currentState,
                previousState,
                changedAt,
                reason,
                stateVersion,
                generationKw,
                consumptionKw,
                batteryPercent,
                temperatureC,
                occurredAt
        );
    }
}
