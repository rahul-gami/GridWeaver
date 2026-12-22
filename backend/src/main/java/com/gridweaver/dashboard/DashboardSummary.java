package com.gridweaver.dashboard;

import java.time.Instant;
import java.util.Map;

public record DashboardSummary(
        String dataMode,
        int registeredDevices,
        Map<String, Long> devicesByState,
        Map<String, Long> devicesByZone,
        double generationKw,
        double consumptionKw,
        double gridBalanceKw,
        Instant timestamp
) {
}
