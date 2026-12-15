package com.gridweaver.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Validated configuration properties for the GridWeaver backend.
 */
@Validated
@ConfigurationProperties(prefix = "gridweaver")
public record GridWeaverProperties(
        @NotBlank String environmentMode,
        @Valid CorsProperties cors,
        @Valid SimulatorProperties simulator,
        @Valid DevicesProperties devices
) {

    public GridWeaverProperties {
        if (cors == null) {
            cors = new CorsProperties(List.of("http://localhost:5173"));
        }
        if (simulator == null) {
            simulator = new SimulatorProperties(25, 60_000, 10);
        }
        if (devices == null) {
            devices = new DevicesProperties(true);
        }
    }

    /**
     * Settings for simulated device catalog seeding.
     */
    public record DevicesProperties(
            boolean seedEnabled
    ) {
    }

    /**
     * Allowed CORS origins for browser dashboard access.
     */
    public record CorsProperties(
            @NotEmpty List<@NotBlank String> allowedOrigins
    ) {
    }

    /**
     * Guardrails and safe default workload limits for the device simulator.
     */
    public record SimulatorProperties(
            @Min(1) int defaultDeviceCount,
            @Min(1) @Max(200_000) int maxDeviceCount,
            @Min(1) @Max(100_000) int defaultEventRatePerSecond
    ) {
        @AssertTrue(message = "maxDeviceCount must be greater than or equal to defaultDeviceCount")
        public boolean isMaxDeviceCountValid() {
            return maxDeviceCount >= defaultDeviceCount;
        }
    }
}
