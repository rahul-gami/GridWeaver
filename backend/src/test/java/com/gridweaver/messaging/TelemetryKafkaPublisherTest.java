package com.gridweaver.messaging;

import com.gridweaver.ingestion.TelemetryEventType;
import com.gridweaver.ingestion.TelemetryIngestionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TelemetryKafkaPublisherTest {

    private KafkaTemplate<String, TelemetryIngestionRequest> kafkaTemplate;
    private TelemetryKafkaPublisher publisher;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        kafkaTemplate = mock(KafkaTemplate.class);
        KafkaMessagingProperties properties =
                new KafkaMessagingProperties(true, "gridweaver.telemetry");
        publisher = new TelemetryKafkaPublisher(kafkaTemplate, properties);
    }

    @Test
    void publishesSchemaVersionOneTelemetryWithDeviceKey() {
        TelemetryIngestionRequest telemetry = new TelemetryIngestionRequest(
                "evt-kafka-001",
                1,
                "battery-zone-a-001",
                "zone-a",
                TelemetryEventType.BATTERY_TELEMETRY,
                Instant.parse("2026-12-23T16:00:00Z"),
                0.0,
                2.4,
                76.0,
                29.0
        );
        when(kafkaTemplate.send(eq("gridweaver.telemetry"),
                eq("battery-zone-a-001"), eq(telemetry)))
                .thenReturn(new CompletableFuture<>());

        publisher.publish(telemetry);

        verify(kafkaTemplate).send("gridweaver.telemetry", "battery-zone-a-001", telemetry);
        assertThat(telemetry.schemaVersion()).isEqualTo(1);
        assertThat(publisher.topic()).isEqualTo("gridweaver.telemetry");
    }
}
