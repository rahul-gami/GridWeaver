
package com.gridweaver.simulator;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SimulatorIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void runsSmallConcurrentTelemetryWorkloadOnVirtualThreads() throws InterruptedException {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<SimulatorRunResponse> started = restTemplate.postForEntity(
                "/api/simulator/start",
                new HttpEntity<>("{\"deviceCount\":100}", headers),
                SimulatorRunResponse.class
        );

        assertThat(started.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(started.getBody()).isNotNull();
        assertThat(started.getBody().status()).isIn("RUNNING", "COMPLETED");
        assertThat(started.getBody().requestedTasks()).isEqualTo(100);

        SimulatorRunResponse result = awaitCompletion(Duration.ofSeconds(10));

        assertThat(result).isNotNull();
        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.completedTasks()).isEqualTo(100);
        assertThat(result.failedTasks()).isZero();
        assertThat(result.throughputTasksPerSecond()).isPositive();
        assertThat(result.javaVersion())
                .startsWith(System.getProperty("java.specification.version"));
    }

    @Test
    void rejectsWorkloadAboveConfiguredTestLimit() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> response = restTemplate.exchange(
                "/api/simulator/start",
                HttpMethod.POST,
                new HttpEntity<>("{\"deviceCount\":1001}", headers),
                String.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private SimulatorRunResponse awaitCompletion(Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        SimulatorRunResponse latest = null;

        while (System.nanoTime() < deadline) {
            ResponseEntity<SimulatorRunResponse> response = restTemplate.getForEntity(
                    "/api/simulator/status",
                    SimulatorRunResponse.class
            );

            latest = response.getBody();

            if (latest != null && !"RUNNING".equals(latest.status())) {
                return latest;
            }

            Thread.sleep(20);
        }

        return latest;
    }
}
