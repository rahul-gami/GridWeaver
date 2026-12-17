
package com.gridweaver.common;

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

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
@Import({TimeConfig.class, CorsConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(GridWeaverProperties.class)
@ActiveProfiles("test")
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsHealthSummaryWithSimulatedModeAndCurrentJavaRuntime() throws Exception {
        mockMvc.perform(get("/api/health").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("gridweaver-backend"))
                .andExpect(jsonPath("$.dataMode").value("SIMULATED"))
                .andExpect(jsonPath("$.javaVersion",
                        startsWith(System.getProperty("java.specification.version"))))
                .andExpect(jsonPath("$.virtualThreadsEnabled").value(true))
                .andExpect(jsonPath("$.activeProfiles", hasItem("test")))
                .andExpect(jsonPath("$.components.backend").value("UP"))
                .andExpect(jsonPath("$.components.kafka").value("NOT_CONFIGURED"))
                .andExpect(jsonPath("$.components.websocket").value("NOT_CONFIGURED"))
                .andExpect(jsonPath("$.components.simulator").value("AVAILABLE"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void rejectsCorsForUnapprovedOrigin() throws Exception {
        mockMvc.perform(get("/api/health").header("Origin", "https://untrusted.example.com"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void returnsStructuredNotFoundErrorForUnknownPath() throws Exception {
        mockMvc.perform(get("/api/unknown-endpoint"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Resource not found"))
                .andExpect(jsonPath("$.path").value("/api/unknown-endpoint"));
    }
}
