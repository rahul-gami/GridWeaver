package com.gridweaver.ingestion;

import com.gridweaver.common.ResourceNotFoundException;
import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.device.Device;
import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceStateSnapshot;
import com.gridweaver.device.DeviceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TelemetryIngestionServiceTest {

    private static final Instant INITIAL_TIME = Instant.parse("2026-12-17T03:00:00Z");
    private static final Instant PROCESSED_TIME = Instant.parse("2026-12-17T03:05:00Z");

    private DeviceRegistry registry;
    private TelemetryIngestionService service;

    @BeforeEach
    void setUp() {
        registry = new DeviceRegistry();
        registry.register(
                new Device("battery-zone-a-001", DeviceType.BATTERY, "zone-a", 13.0160, 77.5750, true, INITIAL_TIME),
                new DeviceStateSnapshot(
                        "battery-zone-a-001", DeviceState.IDLE, null, INITIAL_TIME, "Initial standby", 1L,
                        0.0, 1.2, 78.5, 28.4, INITIAL_TIME
                )
        );
        registry.register(
                new Device("solar-zone-a-001", DeviceType.SOLAR, "zone-a", 13.0185, 77.5712, true, INITIAL_TIME),
                new DeviceStateSnapshot(
                        "solar-zone-a-001", DeviceState.IDLE, null, INITIAL_TIME, "Initial irradiance", 1L,
                        8.4, 0.2, null, 31.4, INITIAL_TIME
                )
        );

        GridWeaverProperties properties = new GridWeaverProperties("SIMULATED", null, null, null);
        service = new TelemetryIngestionService(
                registry,
                properties,
                Clock.fixed(PROCESSED_TIME, ZoneOffset.UTC)
        );
    }

    @Test
    void appliesBatteryTelemetryWithoutChangingStateMachineFields() {
        Instant occurredAt = INITIAL_TIME.plusSeconds(30);

        TelemetryIngestionResponse response = service.ingest(new TelemetryIngestionRequest(
                "evt-battery-001", 1, "battery-zone-a-001", "zone-a", TelemetryEventType.BATTERY_TELEMETRY,
                occurredAt, 0.0, 2.6, 76.2, 29.1
        ));

        assertThat(response.processingStatus()).isEqualTo("APPLIED");
        assertThat(response.processedAt()).isEqualTo(PROCESSED_TIME);
        assertThat(response.status().generationKw()).isZero();
        assertThat(response.status().consumptionKw()).isEqualTo(2.6);
        assertThat(response.status().batteryPercent()).isEqualTo(76.2);
        assertThat(response.status().temperatureC()).isEqualTo(29.1);
        assertThat(response.status().lastTelemetryAt()).isEqualTo(occurredAt);
        assertThat(response.status().currentState()).isEqualTo(DeviceState.IDLE);
        assertThat(response.status().previousState()).isNull();
        assertThat(response.status().changedAt()).isEqualTo(INITIAL_TIME);
        assertThat(response.status().stateVersion()).isEqualTo(1L);
    }

    @Test
    void appliesSolarTelemetryWithNoBatteryPercentage() {
        Instant occurredAt = INITIAL_TIME.plusSeconds(45);

        TelemetryIngestionResponse response = service.ingest(new TelemetryIngestionRequest(
                "evt-solar-001", 1, "solar-zone-a-001", "ZONE-A", TelemetryEventType.SOLAR_TELEMETRY,
                occurredAt, 7.6, 0.3, null, 32.0
        ));

        assertThat(response.zoneId()).isEqualTo("zone-a");
        assertThat(response.status().generationKw()).isEqualTo(7.6);
        assertThat(response.status().batteryPercent()).isNull();
        assertThat(registry.getById("solar-zone-a-001").status().lastTelemetryAt()).isEqualTo(occurredAt);
    }

    @Test
    void rejectsPayloadsThatDoNotMatchTheRegisteredDevice() {
        assertThatThrownBy(() -> service.ingest(new TelemetryIngestionRequest(
                "evt-zone-mismatch", 1, "battery-zone-a-001", "zone-b", TelemetryEventType.BATTERY_TELEMETRY,
                PROCESSED_TIME, 0.0, 1.0, 75.0, 29.0
        )))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Telemetry zoneId does not match registered device zone");

        assertThatThrownBy(() -> service.ingest(new TelemetryIngestionRequest(
                "evt-type-mismatch", 1, "battery-zone-a-001", "zone-a", TelemetryEventType.SOLAR_TELEMETRY,
                PROCESSED_TIME, 0.0, 1.0, null, 29.0
        )))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Telemetry eventType does not match registered device type");

        assertThatThrownBy(() -> service.ingest(new TelemetryIngestionRequest(
                "evt-battery-percent-missing", 1, "battery-zone-a-001", "zone-a", TelemetryEventType.BATTERY_TELEMETRY,
                PROCESSED_TIME, 0.0, 1.0, null, 29.0
        )))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("batteryPercent is required for BATTERY telemetry");

        assertThatThrownBy(() -> service.ingest(new TelemetryIngestionRequest(
                "evt-solar-percent-present", 1, "solar-zone-a-001", "zone-a", TelemetryEventType.SOLAR_TELEMETRY,
                PROCESSED_TIME, 7.0, 0.2, 25.0, 31.0
        )))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("batteryPercent must be omitted for SOLAR telemetry");
    }

    @Test
    void rejectsUnknownDevices() {
        assertThatThrownBy(() -> service.ingest(new TelemetryIngestionRequest(
                "evt-missing-device", 1, "battery-missing-001", "zone-a", TelemetryEventType.BATTERY_TELEMETRY,
                PROCESSED_TIME, 0.0, 1.0, 75.0, 29.0
        )))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Device not found: battery-missing-001");
    }

    @Test
    void rejectsTheSameEventIdWhenItIsReceivedAgain() {
        TelemetryIngestionRequest telemetry = new TelemetryIngestionRequest(
                "evt-duplicate-001", 1, "solar-zone-a-001", "zone-a", TelemetryEventType.SOLAR_TELEMETRY,
                PROCESSED_TIME, 7.0, 0.2, null, 31.0
        );

        service.ingest(telemetry);
        assertThatThrownBy(() -> service.ingest(telemetry))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Duplicate telemetry eventId: evt-duplicate-001");
    }

    @Test
    void rejectsOlderTelemetryFromKafka() {
        TelemetryIngestionRequest newer = new TelemetryIngestionRequest(
                "evt-newer-001", 1, "solar-zone-a-001", "zone-a", TelemetryEventType.SOLAR_TELEMETRY,
                INITIAL_TIME.plusSeconds(60), 8.0, 0.2, null, 31.0
        );
        TelemetryIngestionRequest older = new TelemetryIngestionRequest(
                "evt-older-001", 1, "solar-zone-a-001", "zone-a", TelemetryEventType.SOLAR_TELEMETRY,
                INITIAL_TIME.plusSeconds(30), 6.0, 0.2, null, 31.0
        );

        service.ingestFromKafka(newer);

        assertThatThrownBy(() -> service.ingestFromKafka(older))
                .isInstanceOf(StaleTelemetryException.class)
                .hasMessageContaining("Stale telemetry eventId: evt-older-001");
        assertThat(registry.getById("solar-zone-a-001").status().generationKw()).isEqualTo(8.0);
    }
}
