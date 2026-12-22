package com.gridweaver.simulator;

import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.device.Device;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceStateSnapshot;
import com.gridweaver.device.DeviceType;
import com.gridweaver.ingestion.TelemetryIngestionRequest;
import com.gridweaver.ingestion.TelemetryIngestionResponse;
import com.gridweaver.ingestion.TelemetryIngestionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Unit tests for the run lifecycle of {@link SimulatorService}; no Spring context is needed. */
class SimulatorServiceTest {

    private static final Instant SEEDED_AT = Instant.parse("2026-12-17T03:00:00Z");

    private final GridWeaverProperties properties = new GridWeaverProperties("SIMULATED", null, null, null);
    private final Clock clock = Clock.systemUTC();

    private DeviceRegistry registry;
    private TelemetryIngestionService realIngestion;
    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        registry = new DeviceRegistry();
        for (int i = 1; i <= 3; i++) {
            String battery = "battery-zone-a-00" + i;
            String solar = "solar-zone-a-00" + i;
            registry.register(
                    new Device(battery, DeviceType.BATTERY, "zone-a", 13.0, 77.5, true, SEEDED_AT),
                    new DeviceStateSnapshot(battery, DeviceState.IDLE, null, SEEDED_AT, "Initial standby", 1L,
                            0.0, 1.2, 78.5, 28.4, SEEDED_AT));
            registry.register(
                    new Device(solar, DeviceType.SOLAR, "zone-a", 13.0, 77.5, true, SEEDED_AT),
                    new DeviceStateSnapshot(solar, DeviceState.IDLE, null, SEEDED_AT, "Initial irradiance", 1L,
                            8.4, 0.2, null, 31.4, SEEDED_AT));
        }
        realIngestion = new TelemetryIngestionService(registry, properties, clock);
        executor = Executors.newVirtualThreadPerTaskExecutor();
    }

    @AfterEach
    void tearDown() {
        executor.close();
    }

    @Test
    void reportsIdleBeforeAnyRunHasStarted() {
        SimulatorRunResponse status = serviceWith(realIngestion).status();

        assertThat(status.status()).isEqualTo("IDLE");
        assertThat(status.runId()).isNull();
        assertThat(status.peakConcurrentTasks()).isZero();
    }

    @Test
    void stopEndsARunningWorkloadAndAllowsTheNextRun() throws InterruptedException {
        SimulatorService service = serviceWith(realIngestion);

        service.start(new SimulatorRunRequest(200, 400));
        SimulatorRunResponse stopped = service.stop();

        assertThat(stopped.status()).isEqualTo("STOPPED");
        assertThat(stopped.completedAt()).isNotNull();
        assertThat(stopped.errorMessage()).contains("operator");

        service.start(new SimulatorRunRequest(5, 0));
        assertThat(awaitFinished(service).status()).isEqualTo("COMPLETED");
    }

    @Test
    void completesARunWithConsistentCountersAndLatencies() throws InterruptedException {
        SimulatorService service = serviceWith(realIngestion);

        service.start(new SimulatorRunRequest(500, null));
        SimulatorRunResponse result = awaitFinished(service);

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.requestedTasks()).isEqualTo(500);
        assertThat(result.submittedTasks()).isEqualTo(500);
        assertThat(result.completedTasks()).isEqualTo(500);
        assertThat(result.failedTasks()).isZero();
        assertThat(result.simulatedIoDelayMs()).isEqualTo(1);
        assertThat(result.completedAt()).isNotNull();
        assertThat(result.errorMessage()).isNull();
        assertThat(result.peakConcurrentTasks()).isBetween(1L, 500L);
        assertThat(result.averageTaskLatencyMs()).isLessThanOrEqualTo(result.maxTaskLatencyMs());
        assertThat(result.p95TaskLatencyMs()).isLessThanOrEqualTo(result.p99TaskLatencyMs());
        assertThat(result.p99TaskLatencyMs()).isLessThanOrEqualTo(result.maxTaskLatencyMs());
    }

    @Test
    void usesTheConfiguredDefaultTaskCountWhenNoRequestIsGiven() throws InterruptedException {
        SimulatorService service = serviceWith(realIngestion);

        service.start(null);
        SimulatorRunResponse result = awaitFinished(service);

        assertThat(result.requestedTasks()).isEqualTo(properties.simulator().defaultDeviceCount());
        assertThat(result.status()).isEqualTo("COMPLETED");
    }

    @Test
    void reportsRealOverlapAsPeakConcurrencyWhenTasksWaitLongEnough() throws InterruptedException {
        SimulatorService service = serviceWith(realIngestion);

        service.start(new SimulatorRunRequest(300, 500));
        SimulatorRunResponse result = awaitFinished(service);

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.simulatedIoDelayMs()).isEqualTo(500);
        assertThat(result.peakConcurrentTasks()).isGreaterThan(50L).isLessThanOrEqualTo(300L);
        assertThat(result.averageTaskLatencyMs()).isGreaterThanOrEqualTo(450.0);
    }

    @Test
    void rejectsASecondRunWhileTheFirstIsStillRunning() throws InterruptedException {
        SimulatorService service = serviceWith(realIngestion);

        service.start(new SimulatorRunRequest(200, 400));

        assertThat(service.status().status()).isEqualTo("RUNNING");
        assertThatThrownBy(() -> service.start(new SimulatorRunRequest(10, 0)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already running");

        assertThat(awaitFinished(service).status()).isEqualTo("COMPLETED");
        service.start(new SimulatorRunRequest(5, 0));
        assertThat(awaitFinished(service).completedTasks()).isEqualTo(5);
    }

    @Test
    void rejectsInvalidWorkloadRequests() {
        SimulatorService service = serviceWith(realIngestion);

        assertThatThrownBy(() -> service.start(new SimulatorRunRequest(0, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.start(new SimulatorRunRequest(60_001, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.start(new SimulatorRunRequest(10, 5_001)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("simulatedIoDelayMs");
        assertThatThrownBy(() -> service.start(new SimulatorRunRequest(10, -1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.status().status()).isEqualTo("IDLE");
    }

    @Test
    void rejectsARunWhenNoDevicesAreRegistered() {
        SimulatorService service = new SimulatorService(
                new DeviceRegistry(), realIngestion, properties, clock, executor);

        assertThatThrownBy(() -> service.start(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No simulated devices");
    }

    @Test
    void marksTheRunCompletedWithErrorsWhenTasksThrowRuntimeExceptions() throws InterruptedException {
        SimulatorService service = serviceWith(new FailingIngestion(new IllegalArgumentException("rejected")));

        service.start(new SimulatorRunRequest(50, 0));
        SimulatorRunResponse result = awaitFinished(service);

        assertThat(result.status()).isEqualTo("COMPLETED_WITH_ERRORS");
        assertThat(result.failedTasks()).isEqualTo(50);
        assertThat(result.completedTasks()).isZero();
    }

    @Test
    void marksTheRunFailedAndDoesNotBlockLaterRunsWhenATaskThrowsAnError() throws InterruptedException {
        SimulatorService service = serviceWith(new FailingIngestion(new AssertionError("fatal task error")));

        service.start(new SimulatorRunRequest(20, 0));
        SimulatorRunResponse result = awaitFinished(service);

        assertThat(result.status()).isEqualTo("FAILED");
        assertThat(result.errorMessage()).contains("fatal task error");
        assertThat(result.completedAt()).isNotNull();

        // The failed run must not leave the simulator permanently RUNNING.
        service.start(new SimulatorRunRequest(3, 0));
        assertThat(awaitFinished(service).status()).isEqualTo("FAILED");
    }

    @Test
    void reportsFailedInsteadOfStayingRunningWhenSchedulingFails() {
        ExecutorService closedExecutor = Executors.newVirtualThreadPerTaskExecutor();
        closedExecutor.close();
        SimulatorService service = new SimulatorService(registry, realIngestion, properties, clock, closedExecutor);

        assertThatThrownBy(() -> service.start(new SimulatorRunRequest(5, 0)))
                .isInstanceOf(RejectedExecutionException.class)
                .hasMessageContaining("schedule");

        assertThat(service.status().status()).isEqualTo("FAILED");
        // A second attempt reports the scheduling problem again, not "already running" (HTTP 409).
        assertThatThrownBy(() -> service.start(new SimulatorRunRequest(5, 0)))
                .isInstanceOf(RejectedExecutionException.class)
                .hasMessageContaining("schedule");
    }

    private SimulatorService serviceWith(TelemetryIngestionService ingestion) {
        return new SimulatorService(registry, ingestion, properties, clock, executor);
    }

    private static SimulatorRunResponse awaitFinished(SimulatorService service) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        SimulatorRunResponse latest = service.status();
        while (System.nanoTime() < deadline) {
            latest = service.status();
            if (!"RUNNING".equals(latest.status())) {
                return latest;
            }
            Thread.sleep(10);
        }
        throw new AssertionError("Simulator run did not finish within 30 seconds: " + latest);
    }

    /** Ingestion stand-in that always fails with the supplied throwable. */
    private final class FailingIngestion extends TelemetryIngestionService {

        private final Throwable failure;

        private FailingIngestion(Throwable failure) {
            super(registry, properties, clock);
            this.failure = failure;
        }

        @Override
        public TelemetryIngestionResponse ingest(TelemetryIngestionRequest telemetry) {
            if (failure instanceof Error error) {
                throw error;
            }
            throw (RuntimeException) failure;
        }
    }
}
