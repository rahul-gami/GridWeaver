package com.gridweaver.battery;

import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceState;
import com.gridweaver.ingestion.TelemetryEventType;
import com.gridweaver.ingestion.TelemetryIngestionRequest;
import com.gridweaver.ingestion.TelemetryIngestionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class BatteryTelemetryIntegrationTest {
    @Autowired private TelemetryIngestionService ingestion;
    @Autowired private DeviceRegistry registry;
    @Autowired private BatteryAuditService audit;

    @Test void telemetryDrivesBatteryIntoChargingAndCreatesAuditRecord() {
        String id = "battery-zone-a-001";
        ingestion.ingest(new TelemetryIngestionRequest("day9-surplus-01", 1, id, "zone-a",
                TelemetryEventType.BATTERY_TELEMETRY, Instant.now(), 4.0, 1.0, 70.0, 29.0));
        assertThat(registry.getById(id).status().currentState()).isEqualTo(DeviceState.CHARGING);
        assertThat(audit.recent(20)).anySatisfy(event -> {
            assertThat(event.deviceId()).isEqualTo(id);
            assertThat(event.event()).isEqualTo(BatteryEvent.START_CHARGING);
            assertThat(event.accepted()).isTrue();
        });
    }

    @Test void overheatingTelemetryMovesBatteryToFault() {
        String id = "battery-zone-b-001";
        ingestion.ingest(new TelemetryIngestionRequest("day9-overheat-01", 1, id, "zone-b",
                TelemetryEventType.BATTERY_TELEMETRY, Instant.now(), 0.0, 1.0, 70.0, 75.0));
        assertThat(registry.getById(id).status().currentState()).isEqualTo(DeviceState.FAULT);
    }
}
