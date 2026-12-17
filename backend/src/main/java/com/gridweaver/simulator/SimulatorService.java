package com.gridweaver.simulator;

import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceType;
import com.gridweaver.ingestion.TelemetryEventType;
import com.gridweaver.ingestion.TelemetryIngestionRequest;
import com.gridweaver.ingestion.TelemetryIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

/**
 * Runs bounded simulated telemetry workloads using one Java virtual thread per task.
 * Every task goes through the same validation and registry update path as POST /api/telemetry.
 */
@Service
public class SimulatorService {

    private static final Logger log = LoggerFactory.getLogger(SimulatorService.class);
    private static final String WORKLOAD_DESCRIPTION =
            "One virtual thread per simulated telemetry event; each task applies one validated event " +
            "to the in-memory device registry. No real device or network I/O is performed.";

    private final DeviceRegistry registry;
    private final TelemetryIngestionService ingestionService;
    private final GridWeaverProperties properties;
    private final Clock clock;
    private final ExecutorService virtualThreadExecutor;

    private volatile RunContext currentRun;

    public SimulatorService(
            DeviceRegistry registry,
            TelemetryIngestionService ingestionService,
            GridWeaverProperties properties,
            Clock clock,
            @Qualifier("deviceVirtualThreadExecutor") ExecutorService virtualThreadExecutor
    ) {
        this.registry = registry;
        this.ingestionService = ingestionService;
        this.properties = properties;
        this.clock = clock;
        this.virtualThreadExecutor = virtualThreadExecutor;
    }

    public synchronized SimulatorRunResponse start(SimulatorRunRequest request) {
        if (currentRun != null && currentRun.completedAt == null) {
            throw new IllegalStateException("A simulator workload is already running: " + currentRun.runId);
        }

        int requestedTasks = request == null || request.deviceCount() == null
                ? properties.simulator().defaultDeviceCount()
                : request.deviceCount();
        int maximum = Math.min(properties.simulator().maxDeviceCount(), 60_000);
        if (requestedTasks < 1 || requestedTasks > maximum) {
            throw new IllegalArgumentException("deviceCount must be between 1 and " + maximum);
        }

        List<DeviceRecord> devices = registry.findAll(null, null, null, null);
        if (devices.isEmpty()) {
            throw new IllegalStateException("No simulated devices are registered; enable device seeding first");
        }

        RunContext run = new RunContext(UUID.randomUUID().toString(), requestedTasks, Instant.now(clock));
        currentRun = run;
        CompletableFuture.runAsync(() -> execute(run, devices), virtualThreadExecutor);
        log.info("Started simulated workload {} with {} virtual-thread tasks", run.runId, requestedTasks);
        return toResponse(run);
    }

    public SimulatorRunResponse status() {
        RunContext run = currentRun;
        return run == null ? idleResponse() : toResponse(run);
    }

    private void execute(RunContext run, List<DeviceRecord> devices) {
        List<CompletableFuture<Void>> tasks = new ArrayList<>(run.requestedTasks);
        for (int index = 0; index < run.requestedTasks; index++) {
            final int taskIndex = index;
            tasks.add(CompletableFuture.runAsync(() -> executeOne(run, devices, taskIndex), virtualThreadExecutor));
            run.submitted.increment();
        }
        CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).join();
        run.completedNanos = System.nanoTime();
        run.completedAt = Instant.now(clock);
        run.status = run.failed.sum() == 0 ? "COMPLETED" : "COMPLETED_WITH_ERRORS";
        log.info("Finished simulated workload {}: completed={}, failed={}, durationMs={}",
                run.runId, run.completed.sum(), run.failed.sum(), durationMillis(run));
    }

    private void executeOne(RunContext run, List<DeviceRecord> devices, int taskIndex) {
        long startedNanos = System.nanoTime();
        try {
            // A short wait models an I/O-bound sensor reporting interval without external I/O.
            TimeUnit.MILLISECONDS.sleep(1);
            DeviceRecord target = devices.get(taskIndex % devices.size());
            boolean battery = target.device().deviceType() == DeviceType.BATTERY;
            Instant occurredAt = Instant.now(clock);
            double generation = battery ? 0.0 : 3.0 + (taskIndex % 70) / 10.0;
            double consumption = battery ? 0.5 + (taskIndex % 30) / 10.0 : 0.1 + (taskIndex % 5) / 10.0;
            Double batteryPercent = battery ? 40.0 + (taskIndex % 600) / 10.0 : null;
            TelemetryIngestionRequest telemetry = new TelemetryIngestionRequest(
                    "sim-" + run.runId.replace("-", "") + "-" + taskIndex,
                    1,
                    target.device().deviceId(),
                    target.device().zoneId(),
                    battery ? TelemetryEventType.BATTERY_TELEMETRY : TelemetryEventType.SOLAR_TELEMETRY,
                    occurredAt,
                    generation,
                    consumption,
                    batteryPercent,
                    25.0 + (taskIndex % 150) / 10.0
            );
            ingestionService.ingest(telemetry);
            run.completed.increment();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            run.failed.increment();
        } catch (RuntimeException exception) {
            run.failed.increment();
            log.warn("Simulated telemetry task {} failed in run {}: {}", taskIndex, run.runId,
                    exception.getMessage());
        } finally {
            run.latenciesNanos.add(System.nanoTime() - startedNanos);
        }
    }

    private SimulatorRunResponse idleResponse() {
        return new SimulatorRunResponse(
                properties.environmentMode(), null, "IDLE", 0, 0, 0, 0,
                null, null, 0, 0.0, 0.0, 0.0,
                Runtime.version().toString(), Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory(), WORKLOAD_DESCRIPTION
        );
    }

    private SimulatorRunResponse toResponse(RunContext run) {
        long durationMs = durationMillis(run);
        long completed = run.completed.sum();
        long failed = run.failed.sum();
        long latencyCount = run.latenciesNanos.size();
        double averageLatencyMs = latencyCount == 0 ? 0.0
                : run.latenciesNanos.stream().mapToLong(Long::longValue).average().orElse(0.0) / 1_000_000.0;
        double p95LatencyMs = percentile95(run.latenciesNanos);
        double throughput = durationMs <= 0 ? 0.0 : completed * 1_000.0 / durationMs;
        return new SimulatorRunResponse(
                properties.environmentMode(), run.runId, run.status,
                run.requestedTasks, run.submitted.sum(), completed, failed,
                run.startedAt, run.completedAt, durationMs, round(throughput),
                round(averageLatencyMs), round(p95LatencyMs), Runtime.version().toString(),
                Runtime.getRuntime().availableProcessors(), Runtime.getRuntime().maxMemory(),
                WORKLOAD_DESCRIPTION
        );
    }

    private static long durationMillis(RunContext run) {
        long endNanos = run.completedNanos == 0L ? System.nanoTime() : run.completedNanos;
        return Math.max(0, TimeUnit.NANOSECONDS.toMillis(
                Math.max(0, endNanos - run.startedNanos)));
    }

    private static double percentile95(ConcurrentLinkedQueue<Long> samples) {
        if (samples.isEmpty()) {
            return 0.0;
        }
        List<Long> sorted = samples.stream().sorted(Comparator.naturalOrder()).toList();
        int index = Math.max(0, (int) Math.ceil(sorted.size() * 0.95) - 1);
        return round(sorted.get(index) / 1_000_000.0);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static final class RunContext {
        private final String runId;
        private final int requestedTasks;
        private final Instant startedAt;
        private final long startedNanos;
        private final LongAdder submitted = new LongAdder();
        private final LongAdder completed = new LongAdder();
        private final LongAdder failed = new LongAdder();
        private final ConcurrentLinkedQueue<Long> latenciesNanos = new ConcurrentLinkedQueue<>();
        private volatile Instant completedAt;
        private volatile long completedNanos;
        private volatile String status = "RUNNING";

        private RunContext(String runId, int requestedTasks, Instant startedAt) {
            this.runId = runId;
            this.requestedTasks = requestedTasks;
            this.startedAt = startedAt;
            this.startedNanos = System.nanoTime();
        }
    }
}
