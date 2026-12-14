package com.gridweaver.common;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Application health and readiness summary returned by {@code GET /api/health}.
 */
public record HealthResponse(
        String status,
        String service,
        String dataMode,
        String javaVersion,
        boolean virtualThreadsEnabled,
        List<String> activeProfiles,
        Map<String, String> components,
        Instant timestamp
) {
}
