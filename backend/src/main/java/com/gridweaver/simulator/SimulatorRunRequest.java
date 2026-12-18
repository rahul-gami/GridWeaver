package com.gridweaver.simulator;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Optional workload overrides. Omitted fields fall back to the configured defaults.
 *
 * @param deviceCount       number of virtual-thread tasks to run (1 to 60,000, further capped by configuration)
 * @param simulatedIoDelayMs how long each task waits to model a sensor reporting interval, 0 to 5,000 ms
 *                          (default 1 ms). A longer delay keeps tasks alive at the same time, which is what
 *                          makes the reported peak concurrency demonstrate real overlap.
 */
public record SimulatorRunRequest(
        @Min(1) @Max(60_000) Integer deviceCount,
        @Min(0) @Max(5_000) Integer simulatedIoDelayMs
) {
}
