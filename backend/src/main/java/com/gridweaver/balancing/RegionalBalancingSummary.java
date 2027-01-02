package com.gridweaver.balancing;

import com.gridweaver.dashboard.ZoneMetrics;

import java.time.Instant;
import java.util.List;

public record RegionalBalancingSummary(
        double netGridBalanceKw,
        double transferLimitKw,
        List<ZoneMetrics> zones,
        List<BalancingDecision> decisions,
        Instant evaluatedAt
) {
}
