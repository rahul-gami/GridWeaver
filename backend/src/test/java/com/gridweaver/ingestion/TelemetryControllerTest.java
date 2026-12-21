package com.gridweaver.ingestion;

import com.gridweaver.battery.BatteryTelemetryService;
import com.gridweaver.common.GlobalExceptionHandler;
import com.gridweaver.config.CorsConfig;
import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.config.TimeConfig;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.SeededDeviceCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TelemetryController.class)
@Import({
        DeviceRegistry.class,
        SeededDeviceCatalog.class,
        TelemetryIngestionService.class,
        TimeConfig.class,
        CorsConfig.class,
        GlobalExceptionHandler.class
})
@EnableConfigurationProperties(GridWeaverProperties.class)
@ActiveProfiles("test")
class TelemetryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BatteryTelemetryService batteryTelemetryService;

    @Autowired
    private DeviceRegistry deviceRegistry;

    @BeforeEach
    void configureBatteryTelemetryMock() {
        when(batteryTelemetryService.evaluate(anyString()))
                .thenAnswer(invocation -> deviceRegistry.getById(invocation.getArgument(0)));
    }

    @Test
    void acceptsValidTelemetryAndReturnsTheUpdatedAuthoritativeSnapshot() throws Exception {
        mockMvc.perform(post("/api/telemetry")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-controller-001",
                                  "schemaVersion": 1,
                                  "deviceId": "battery-zone-a-001",
                                  "zoneId": "zone-a",
                                  "eventType": "BATTERY_TELEMETRY",
                                  "occurredAt": "2026-12-17T03:05:00Z",
                                  "generationKw": 0.0,
                                  "consumptionKw": 2.4,
                                  "batteryPercent": 76.2,
                                  "temperatureC": 29.0
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataMode").value("SIMULATED"))
                .andExpect(jsonPath("$.processingStatus").value("APPLIED"))
                .andExpect(jsonPath("$.eventId").value("evt-controller-001"))
                .andExpect(jsonPath("$.deviceId").value("battery-zone-a-001"))
                .andExpect(jsonPath("$.status.currentState").value("IDLE"))
                .andExpect(jsonPath("$.status.stateVersion").value(1))
                .andExpect(jsonPath("$.status.consumptionKw").value(2.4))
                .andExpect(jsonPath("$.status.batteryPercent").value(76.2))
                .andExpect(jsonPath("$.status.lastTelemetryAt").value("2026-12-17T03:05:00Z"));
    }

    @Test
    void returnsStructuredValidationErrorsForInvalidTelemetryFields() throws Exception {
        mockMvc.perform(post("/api/telemetry")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": " ",
                                  "schemaVersion": 2,
                                  "deviceId": "battery-zone-a-001",
                                  "zoneId": "zone-a",
                                  "eventType": "BATTERY_TELEMETRY",
                                  "occurredAt": "2026-12-17T03:05:00Z",
                                  "generationKw": -0.1,
                                  "consumptionKw": 100000.1,
                                  "batteryPercent": 100.1,
                                  "temperatureC": 151.0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.validationErrors.eventId").exists())
                .andExpect(jsonPath("$.validationErrors.schemaVersion").value("only schemaVersion 1 is supported"))
                .andExpect(jsonPath("$.validationErrors.generationKw").exists())
                .andExpect(jsonPath("$.validationErrors.consumptionKw").exists())
                .andExpect(jsonPath("$.validationErrors.batteryPercent").exists())
                .andExpect(jsonPath("$.validationErrors.temperatureC").exists());
    }

    @Test
    void rejectsTelemetryThatDoesNotMatchTheRegisteredDevice() throws Exception {
        mockMvc.perform(post("/api/telemetry")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-controller-mismatch",
                                  "schemaVersion": 1,
                                  "deviceId": "battery-zone-a-001",
                                  "zoneId": "zone-b",
                                  "eventType": "BATTERY_TELEMETRY",
                                  "occurredAt": "2026-12-17T03:05:00Z",
                                  "generationKw": 0.0,
                                  "consumptionKw": 2.4,
                                  "batteryPercent": 76.2,
                                  "temperatureC": 29.0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Telemetry zoneId does not match registered device zone"));
    }
}
