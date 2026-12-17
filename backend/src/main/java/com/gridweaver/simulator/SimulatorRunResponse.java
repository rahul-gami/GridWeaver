package com.gridweaver.simulator;

import java.time.Instant;

/** Current or completed measurement snapshot for one simulated workload run. */
public record SimulatorRunResponse(
        String dataMode,
        String runId,
        String status,
        int requestedTasks,
        long submittedTasks,
        long completedTasks,
        long failedTasks,
        Instant startedAt,
        Instant completedAt,
        long durationMs,
        double throughputTasksPerSecond,
        double averageTaskLatencyMs,
        double p95TaskLatencyMs,
        String javaVersion,
        int availableProcessors,
        long maxMemoryBytes,
        String workloadDescription
) {
}
