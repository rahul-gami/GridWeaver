package com.gridweaver.ingestion;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * Version 1 telemetry payload accepted from a simulated GridWeaver device.
 */
@JsonIgnoreProperties(ignoreUnknown = false)
public record TelemetryIngestionRequest(
        @NotBlank
        @Size(max = 128)
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._:-]*$", message = "must use letters, digits, '.', '_', ':', or '-'")
        String eventId,
        @NotNull
        @Min(1)
        @Max(value = 1, message = "only schemaVersion 1 is supported")
        Integer schemaVersion,
        @NotBlank
        @Size(max = 128)
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._:-]*$", message = "must use letters, digits, '.', '_', ':', or '-'")
        String deviceId,
        @NotBlank
        @Size(max = 128)
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._:-]*$", message = "must use letters, digits, '.', '_', ':', or '-'")
        String zoneId,
        @NotNull TelemetryEventType eventType,
        @NotNull Instant occurredAt,
        @NotNull
        @DecimalMin(value = "0.0", inclusive = true)
        @DecimalMax(value = "100000.0")
        Double generationKw,
        @NotNull
        @DecimalMin(value = "0.0", inclusive = true)
        @DecimalMax(value = "100000.0")
        Double consumptionKw,
        @DecimalMin(value = "0.0", inclusive = true)
        @DecimalMax(value = "100.0")
        Double batteryPercent,
        @NotNull
        @DecimalMin(value = "-80.0")
        @DecimalMax(value = "150.0")
        Double temperatureC
) {

    public TelemetryIngestionRequest {
        eventId = trim(eventId);
        deviceId = trim(deviceId);
        zoneId = trim(zoneId);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
