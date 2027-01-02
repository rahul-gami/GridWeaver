package com.gridweaver.balancing;

import jakarta.validation.constraints.DecimalMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "gridweaver.balancing")
public record BalancingProperties(
        @DecimalMin("0.1") double defaultTransferLimitKw,
        @DecimalMin("0.0") double minimumSurplusKw
) {
    public BalancingProperties {
        if (defaultTransferLimitKw <= 0) defaultTransferLimitKw = 25.0;
        if (minimumSurplusKw < 0) minimumSurplusKw = 0.1;
    }
}
