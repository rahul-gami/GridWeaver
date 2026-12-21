package com.gridweaver.ingestion;

import com.gridweaver.device.DeviceDetailResponse;
import com.gridweaver.device.DeviceState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class TelemetryIntegrationTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-12-17T04:30:00Z");

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void ingestsTelemetryAndMakesItAvailableThroughTheDeviceApi() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String request = """
                {
                  "eventId": "evt-integration-001",
                  "schemaVersion": 1,
                  "deviceId": "battery-zone-d-003",
                  "zoneId": "zone-d",
                  "eventType": "BATTERY_TELEMETRY",
                  "occurredAt": "2026-12-17T04:30:00Z",
                  "generationKw": 0.0,
                  "consumptionKw": 1.8,
                  "batteryPercent": 74.5,
                  "temperatureC": 28.7
                }
                """;

        ResponseEntity<TelemetryIngestionResponse> ingestionResponse = restTemplate.postForEntity(
                "/api/telemetry",
                new HttpEntity<>(request, headers),
                TelemetryIngestionResponse.class
        );

        assertThat(ingestionResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ingestionResponse.getBody()).isNotNull();
        assertThat(ingestionResponse.getBody().processingStatus()).isEqualTo("APPLIED");
        assertThat(ingestionResponse.getBody().status().lastTelemetryAt()).isEqualTo(OCCURRED_AT);

        ResponseEntity<DeviceDetailResponse> deviceResponse = restTemplate.getForEntity(
                "/api/devices/battery-zone-d-003",
                DeviceDetailResponse.class
        );

        assertThat(deviceResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(deviceResponse.getBody()).isNotNull();
        assertThat(deviceResponse.getBody().status().currentState()).isEqualTo(DeviceState.DISCHARGING);
        assertThat(deviceResponse.getBody().status().consumptionKw()).isEqualTo(1.8);
        assertThat(deviceResponse.getBody().status().batteryPercent()).isEqualTo(74.5);
        assertThat(deviceResponse.getBody().status().lastTelemetryAt()).isEqualTo(OCCURRED_AT);
    }
}
