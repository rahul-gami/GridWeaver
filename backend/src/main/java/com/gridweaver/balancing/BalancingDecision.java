package com.gridweaver.balancing;

import java.time.Instant;

public record BalancingDecision(
        String sourceZoneId,
        String targetZoneId,
        double requestedKw,
        double approvedKw,
        boolean accepted,
        String reason,
        Instant decidedAt
) {
}
