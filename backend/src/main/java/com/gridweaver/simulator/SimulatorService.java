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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;

/**
 * Runs bounded simulated telemetry workloads using one Java virtual thread per task.
 * Every task goes through the same validation and registry update path as POST /api/telemetry.
 *
 * <p>Run lifecycle: a run is {@code RUNNING} until it publishes an immutable {@link Outcome}. The outcome is
 * always published (even when a task throws an {@link Error} or scheduling fails), so a run can never stay
 * {@code RUNNING} forever and block later runs.</p>
 */
@Service
public class SimulatorService {

    static final int DEFAULT_IO_DELAY_MS = 1;
    static final int ABSOLUTE_MAX_TASKS = 60_000;
    static final int ABSOLUTE_MAX_IO_DELAY_MS = 5_000;

    private static final Logger log = LoggerFactory.getLogger(SimulatorService.class);
    private static final String WORKLOAD_DESCRIPTION =
            "One virtual thread per simulated telemetry event; each task waits for the configured simulated "
                    + "I/O delay, then applies one validated event to the in-memory device registry. "
                    + "No real device or network I/O is performed.";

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
        RunContext previous = currentRun;
        if (previous != null && previous.outcome == null) {
            throw new IllegalStateException("A simulator workload is already running: " + previous.runId);
        }

        int requestedTasks = request == null || request.deviceCount() == null
                ? properties.simulator().defaultDeviceCount()
                : request.deviceCount();
        int maximum = Math.min(properties.simulator().maxDeviceCount(), ABSOLUTE_MAX_TASKS);
        if (requestedTasks < 1 || requestedTasks > maximum) {
            throw new IllegalArgumentException("deviceCount must be between 1 and " + maximum);
        }

        int ioDelayMs = request == null || request.simulatedIoDelayMs() == null
                ? DEFAULT_IO_DELAY_MS
                : request.simulatedIoDelayMs();
        if (ioDelayMs < 0 || ioDelayMs > ABSOLUTE_MAX_IO_DELAY_MS) {
            throw new IllegalArgumentException(
                    "simulatedIoDelayMs must be between 0 and " + ABSOLUTE_MAX_IO_DELAY_MS);
        }

        List<DeviceRecord> devices = registry.findAll(null, null, null, null);
        if (devices.isEmpty()) {
            throw new IllegalStateException("No simulated devices are registered; enable device seeding first");
        }

        RunContext run = new RunContext(
                UUID.randomUUID().toString(), requestedTasks, ioDelayMs, Instant.now(clock));
        currentRun = run;
        try {
            CompletableFuture.runAsync(() -> execute(run, devices), virtualThreadExecutor);
        } catch (RuntimeException schedulingFailure) {
            finish(run, schedulingFailure);
            // A server-side problem, not a client conflict: do not let it be reported as HTTP 409.
            throw new RejectedExecutionException("Could not schedule the simulator workload", schedulingFailure);
        }
        log.info("Started simulated workload {} with {} virtual-thread tasks (simulated I/O delay {} ms)",
                run.runId, requestedTasks, ioDelayMs);
        return toResponse(run);
    }

    public SimulatorRunResponse status() {
        RunContext run = currentRun;
        return run == null ? idleResponse() : toResponse(run);
    }

    public synchronized SimulatorRunResponse stop() {
        RunContext run = currentRun;
        if (run == null || run.outcome != null) {
            throw new IllegalStateException("No simulator workload is currently running");
        }
        run.cancelled.set(true);
        run.outcome = new Outcome("STOPPED", Instant.now(clock), System.nanoTime(),
                "Stopped by operator");
        log.warn("Simulator workload {} stopped by operator", run.runId);
        return toResponse(run);
    }

    private void execute(RunContext run, List<DeviceRecord> devices) {
        Throwable failure = null;
        try {
            List<CompletableFuture<Void>> tasks = new ArrayList<>(run.requestedTasks);
            try {
                for (int index = 0; index < run.requestedTasks; index++) {
                    final int taskIndex = index;
                    tasks.add(CompletableFuture.runAsync(
                            () -> executeOne(run, devices, taskIndex), virtualThreadExecutor));
                    run.submitted.increment();
                }
            } catch (Throwable submissionFailure) {
                failure = submissionFailure;
            }
            try {
                // Always wait for tasks that were already submitted, even if submission stopped early.
                CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).join();
            } catch (Throwable taskFailure) {
                if (failure == null) {
                    failure = taskFailure;
                }
            }
        } catch (Throwable unexpected) {
            if (failure == null) {
                failure = unexpected;
            }
        } finally {
            finish(run, failure);
        }
    }

    /** Publishes the final outcome exactly once. After this call a new run may start. */
    private void finish(RunContext run, Throwable failure) {
        if (run.outcome != null) {
            return;
        }
        String status;
        String errorMessage = null;
        if (failure != null) {
            status = "FAILED";
            Throwable root = failure instanceof java.util.concurrent.CompletionException && failure.getCause() != null
                    ? failure.getCause()
                    : failure;
            errorMessage = root.getClass().getSimpleName() + ": " + root.getMessage();
            log.error("Simulated workload {} failed", run.runId, root);
        } else {
            status = run.failed.sum() == 0 ? "COMPLETED" : "COMPLETED_WITH_ERRORS";
        }
        run.outcome = new Outcome(status, Instant.now(clock), System.nanoTime(), errorMessage);
        log.info("Finished simulated workload {}: status={}, completed={}, failed={}, peakConcurrent={}, durationMs={}",
                run.runId, status, run.completed.sum(), run.failed.sum(), run.peakConcurrent.get(),
                durationMillis(run));
    }

    private void executeOne(RunContext run, List<DeviceRecord> devices, int taskIndex) {
        long startedNanos = System.nanoTime();
        int inFlight = run.inFlight.incrementAndGet();
        run.peakConcurrent.accumulateAndGet(inFlight, Math::max);
        try {
            if (run.cancelled.get()) {
                run.failed.increment();
                return;
            }
            // A wait models an I/O-bound sensor reporting interval without any external I/O.
            if (run.ioDelayMs > 0) {
                TimeUnit.MILLISECONDS.sleep(run.ioDelayMs);
            }
            if (run.cancelled.get()) {
                run.failed.increment();
                return;
            }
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
            run.inFlight.decrementAndGet();
            run.latencies.record(System.nanoTime() - startedNanos);
        }
    }

    private SimulatorRunResponse idleResponse() {
        return new SimulatorRunResponse(
                properties.environmentMode(), null, "IDLE", 0, 0, 0, 0,
                null, null, 0, 0.0, 0.0, 0.0,
                Runtime.version().toString(), Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory(), WORKLOAD_DESCRIPTION,
                0.0, 0.0, 0, DEFAULT_IO_DELAY_MS, null
        );
    }

    private SimulatorRunResponse toResponse(RunContext run) {
        // Read the outcome once so status, completion time and error always belong together.
        Outcome outcome = run.outcome;
        long durationMs = durationMillis(run, outcome);
        long completed = run.completed.sum();
        long failed = run.failed.sum();
        double throughput = durationMs <= 0 ? 0.0 : completed * 1_000.0 / durationMs;
        return new SimulatorRunResponse(
                properties.environmentMode(),
                run.runId,
                outcome == null ? "RUNNING" : outcome.status,
                run.requestedTasks,
                run.submitted.sum(),
                completed,
                failed,
                run.startedAt,
                outcome == null ? null : outcome.completedAt,
                durationMs,
                round(throughput),
                round(run.latencies.meanNanos() / 1_000_000.0),
                round(run.latencies.percentileNanos(95.0) / 1_000_000.0),
                Runtime.version().toString(),
                Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory(),
                WORKLOAD_DESCRIPTION,
                round(run.latencies.percentileNanos(99.0) / 1_000_000.0),
                round(run.latencies.maxNanos() / 1_000_000.0),
                run.peakConcurrent.get(),
                run.ioDelayMs,
                outcome == null ? null : outcome.errorMessage
        );
    }

    private static long durationMillis(RunContext run) {
        return durationMillis(run, run.outcome);
    }

    private static long durationMillis(RunContext run, Outcome outcome) {
        long endNanos = outcome == null ? System.nanoTime() : outcome.completedNanos;
        return Math.max(0, TimeUnit.NANOSECONDS.toMillis(Math.max(0, endNanos - run.startedNanos)));
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /** Immutable final result of a run; publishing it is what marks the run as finished. */
    private record Outcome(String status, Instant completedAt, long completedNanos, String errorMessage) {
    }

    private static final class RunContext {
        private final String runId;
        private final int requestedTasks;
        private final int ioDelayMs;
        private final Instant startedAt;
        private final long startedNanos;
        private final LongAdder submitted = new LongAdder();
        private final LongAdder completed = new LongAdder();
        private final LongAdder failed = new LongAdder();
        private final AtomicInteger inFlight = new AtomicInteger();
        private final AtomicInteger peakConcurrent = new AtomicInteger();
        private final AtomicBoolean cancelled = new AtomicBoolean();
        private final LatencyHistogram latencies = new LatencyHistogram();
        private volatile Outcome outcome;

        private RunContext(String runId, int requestedTasks, int ioDelayMs, Instant startedAt) {
            this.runId = runId;
            this.requestedTasks = requestedTasks;
            this.ioDelayMs = ioDelayMs;
            this.startedAt = startedAt;
            this.startedNanos = System.nanoTime();
        }
    }
}
