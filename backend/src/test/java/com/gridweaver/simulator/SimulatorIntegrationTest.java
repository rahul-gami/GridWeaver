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

/**
 * HTTP-level tests for the simulator. Every test waits for its run to finish before returning, because the
 * Spring context (and therefore the simulator's single active run) is shared between test classes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SimulatorIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void runsSmallConcurrentTelemetryWorkloadOnVirtualThreads() throws InterruptedException {
        ResponseEntity<SimulatorRunResponse> started = start("{\"deviceCount\":100}");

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
    void reportsPeakConcurrencyOverHttpWhenTasksOverlap() throws InterruptedException {
        ResponseEntity<SimulatorRunResponse> started = start("{\"deviceCount\":200,\"simulatedIoDelayMs\":400}");

        assertThat(started.getStatusCode()).isEqualTo(HttpStatus.OK);

        SimulatorRunResponse result = awaitCompletion(Duration.ofSeconds(20));

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.completedTasks()).isEqualTo(200);
        assertThat(result.simulatedIoDelayMs()).isEqualTo(400);
        assertThat(result.peakConcurrentTasks()).isGreaterThan(50L);
        assertThat(result.peakConcurrentTasks()).isLessThanOrEqualTo(200L);
        assertThat(result.maxTaskLatencyMs()).isGreaterThanOrEqualTo(400.0);
    }

    @Test
    void rejectsASecondWorkloadWhileOneIsRunning() throws InterruptedException {
        ResponseEntity<SimulatorRunResponse> first = start("{\"deviceCount\":300,\"simulatedIoDelayMs\":600}");
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> second = restTemplate.exchange(
                "/api/simulator/start",
                HttpMethod.POST,
                jsonBody("{\"deviceCount\":10}"),
                String.class
        );

        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(awaitCompletion(Duration.ofSeconds(20)).status()).isEqualTo("COMPLETED");
    }

    @Test
    void rejectsWorkloadAboveConfiguredTestLimit() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/simulator/start",
                HttpMethod.POST,
                jsonBody("{\"deviceCount\":1001}"),
                String.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsAnOutOfRangeSimulatedIoDelay() {
        ResponseEntity<String> tooLong = restTemplate.exchange(
                "/api/simulator/start",
                HttpMethod.POST,
                jsonBody("{\"deviceCount\":10,\"simulatedIoDelayMs\":5001}"),
                String.class
        );
        ResponseEntity<String> negative = restTemplate.exchange(
                "/api/simulator/start",
                HttpMethod.POST,
                jsonBody("{\"deviceCount\":10,\"simulatedIoDelayMs\":-1}"),
                String.class
        );

        assertThat(tooLong.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(negative.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private ResponseEntity<SimulatorRunResponse> start(String json) {
        return restTemplate.postForEntity("/api/simulator/start", jsonBody(json), SimulatorRunResponse.class);
    }

    private static HttpEntity<String> jsonBody(String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(json, headers);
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
