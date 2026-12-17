package com.gridweaver.simulator;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Optional workload override. When omitted, the configured default is used. */
public record SimulatorRunRequest(
        @Min(1) @Max(60_000) Integer deviceCount
) {
}
