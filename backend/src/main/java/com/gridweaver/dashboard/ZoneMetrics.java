package com.gridweaver.dashboard;

import java.time.Instant;

public record ZoneMetrics(
        String zoneId,
        int deviceCount,
        int solarCount,
        int batteryCount,
        double generationKw,
        double consumptionKw,
        double surplusKw,
        double deficitKw,
        Instant measuredAt
) {
}
