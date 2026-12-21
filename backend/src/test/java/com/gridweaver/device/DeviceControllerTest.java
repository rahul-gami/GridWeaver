package com.gridweaver.device;

import com.gridweaver.common.GlobalExceptionHandler;
import com.gridweaver.battery.BatteryTelemetryService;
import org.springframework.boot.test.mock.mockito.MockBean;
import com.gridweaver.config.CorsConfig;
import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.config.TimeConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DeviceController.class)
@Import({
        DeviceRegistry.class,
        SeededDeviceCatalog.class,
        TimeConfig.class,
        CorsConfig.class,
        GlobalExceptionHandler.class
})
@EnableConfigurationProperties(GridWeaverProperties.class)
@ActiveProfiles("test")
class DeviceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BatteryTelemetryService batteryTelemetry;

    @Test
    void listsSeededDevicesAndSupportsFilters() throws Exception {
        mockMvc.perform(get("/api/devices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataMode").value("SIMULATED"))
                .andExpect(jsonPath("$.total").value(24))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.devices", hasSize(24)));

        mockMvc.perform(get("/api/devices")
                        .param("zoneId", "zone-a")
                        .param("type", "BATTERY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.devices[*].device.zoneId", everyItem(is("zone-a"))))
                .andExpect(jsonPath("$.devices[*].device.deviceType", everyItem(is("BATTERY"))));

        mockMvc.perform(get("/api/devices")
                        .param("zone", "zone-c")
                        .param("state", "FAULT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.devices[0].device.deviceId").value("battery-zone-c-003"));
    }

    @Test
    void returnsDeviceDetailAndStructuredErrorsForMissingOrInvalidRequests() throws Exception {
        mockMvc.perform(get("/api/devices/battery-zone-a-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataMode").value("SIMULATED"))
                .andExpect(jsonPath("$.device.deviceId").value("battery-zone-a-001"))
                .andExpect(jsonPath("$.device.deviceType").value("BATTERY"))
                .andExpect(jsonPath("$.device.zoneId").value("zone-a"))
                .andExpect(jsonPath("$.status.currentState").value("IDLE"))
                .andExpect(jsonPath("$.status.batteryPercent").value(78.5));

        mockMvc.perform(get("/api/devices/unknown-device-999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Device not found: unknown-device-999"));

        mockMvc.perform(get("/api/devices").param("state", "INVALID_STATE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'state'"));
    }
}
