package com.gridweaver.ingestion;

import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.device.Device;
import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceType;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

/**
 * Validates and applies simulated telemetry to the backend-owned device registry.
 *
 * <p>Battery state transitions deliberately remain outside this service until the scheduled
 * state-machine phase. Ingestion only refreshes telemetry values and their timestamp.</p>
 */
@Service
public class TelemetryIngestionService {

    private static final String APPLIED = "APPLIED";

    private final DeviceRegistry registry;
    private final GridWeaverProperties properties;
    private final Clock clock;

    public TelemetryIngestionService(
            DeviceRegistry registry,
            GridWeaverProperties properties,
            Clock clock
    ) {
        this.registry = registry;
        this.properties = properties;
        this.clock = clock;
    }

    public TelemetryIngestionResponse ingest(TelemetryIngestionRequest telemetry) {
        if (telemetry == null) {
            throw new IllegalArgumentException("telemetry payload must not be null");
        }

        DeviceRecord existing = registry.getById(telemetry.deviceId());
        validateDeviceCompatibility(existing.device(), telemetry);

        DeviceRecord updated = registry.updateSnapshot(existing.device().deviceId(), current -> current.withTelemetry(
                telemetry.occurredAt(),
                telemetry.generationKw(),
                telemetry.consumptionKw(),
                telemetry.batteryPercent(),
                telemetry.temperatureC()
        ));
        Instant processedAt = Instant.now(clock);

        return new TelemetryIngestionResponse(
                properties.environmentMode(),
                APPLIED,
                telemetry.eventId(),
                updated.device().deviceId(),
                updated.device().zoneId(),
                telemetry.eventType(),
                telemetry.occurredAt(),
                processedAt,
                updated.status()
        );
    }

    private static void validateDeviceCompatibility(Device device, TelemetryIngestionRequest telemetry) {
        if (!device.enabled()) {
            throw new IllegalArgumentException("Telemetry cannot be accepted for disabled device: " + device.deviceId());
        }
        if (!device.zoneId().equalsIgnoreCase(telemetry.zoneId())) {
            throw new IllegalArgumentException("Telemetry zoneId does not match registered device zone");
        }
        if (telemetry.eventType() == null || telemetry.eventType().expectedDeviceType() != device.deviceType()) {
            throw new IllegalArgumentException("Telemetry eventType does not match registered device type");
        }
        if (device.deviceType() == DeviceType.BATTERY && telemetry.batteryPercent() == null) {
            throw new IllegalArgumentException("batteryPercent is required for BATTERY telemetry");
        }
        if (device.deviceType() == DeviceType.SOLAR && telemetry.batteryPercent() != null) {
            throw new IllegalArgumentException("batteryPercent must be omitted for SOLAR telemetry");
        }
    }
}
