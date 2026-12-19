package com.gridweaver.battery;

/**
 * Events that can drive a battery device between operational states.
 *
 * <p>Events are requests, not facts: the transition table decides whether an event is accepted for the
 * battery's current state. Day 9 derives these events from telemetry using the configured guard thresholds.</p>
 */
public enum BatteryEvent {
    /** Surplus generation is available and the battery has room to charge. */
    START_CHARGING,
    /** Demand exceeds generation and the battery has energy to supply. */
    START_DISCHARGING,
    /** Charging or discharging should stop and the battery should rest. */
    GO_IDLE,
    /** A fault condition (for example over-temperature) was detected. Highest priority. */
    FAULT_DETECTED,
    /** An operator explicitly clears a fault. The only way out of {@code FAULT}. */
    RESET
}
