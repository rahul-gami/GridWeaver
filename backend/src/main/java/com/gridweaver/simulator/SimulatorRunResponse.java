package com.gridweaver.simulator;

import java.time.Instant;

/**
 * Current or completed measurement snapshot for one simulated workload run.
 *
 * <p>Latencies come from a fixed-memory histogram: the mean and maximum are exact, while p95/p99 are
 * accurate to about 3%. {@code peakConcurrentTasks} is the highest number of tasks that were executing at
 * the same moment during the run.</p>
 */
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
        String workloadDescription,
        double p99TaskLatencyMs,
        double maxTaskLatencyMs,
        long peakConcurrentTasks,
        int simulatedIoDelayMs,
        String errorMessage
) {
}
