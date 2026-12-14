package com.gridweaver.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class HealthEndpointIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void apiHealthAndRestrictedActuatorEndpointsBehaveSafely() {
        ResponseEntity<HealthResponse> apiResponse =
                restTemplate.getForEntity("/api/health", HealthResponse.class);
        assertThat(apiResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(apiResponse.getBody()).isNotNull();
        assertThat(apiResponse.getBody().status()).isEqualTo("UP");
        assertThat(apiResponse.getBody().dataMode()).isEqualTo("SIMULATED");
        assertThat(apiResponse.getBody().virtualThreadsEnabled()).isTrue();

        ResponseEntity<String> actuatorHealth =
                restTemplate.getForEntity("/actuator/health", String.class);
        assertThat(actuatorHealth.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(actuatorHealth.getBody()).contains("\"status\":\"UP\"");

        ResponseEntity<String> actuatorEnv =
                restTemplate.getForEntity("/actuator/env", String.class);
        assertThat(actuatorEnv.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
