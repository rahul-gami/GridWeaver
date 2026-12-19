package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceStateSnapshot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the real Spring State Machine inside the real application context and checks it against
 * {@link BatteryTransitionTable}, which is the documented source of truth.
 */
@SpringBootTest
@ActiveProfiles("test")
class BatteryStateMachineServiceTest {

    private static final Instant SEEDED_AT = Instant.parse("2026-12-18T03:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-18T03:10:00Z");

    @Autowired
    private BatteryStateMachineService service;

    @Test
    void behavesExactlyLikeTheTransitionTableForEveryStateAndEvent() {
        for (DeviceState state : DeviceState.values()) {
            for (BatteryEvent event : BatteryEvent.values()) {
                Optional<DeviceState> expected = BatteryTransitionTable.targetFor(state, event);

                BatteryTransitionResult result = service.evaluate(snapshotIn(state), event, NOW, "table check");

                assertThat(result.accepted()).as("%s + %s accepted", state, event).isEqualTo(expected.isPresent());
                assertThat(result.from()).as("%s + %s from", state, event).isEqualTo(state);
                assertThat(result.to()).as("%s + %s to", state, event).isEqualTo(expected.orElse(state));
                assertThat(result.event()).isEqualTo(event);
                assertThat(result.snapshot().currentState()).isEqualTo(expected.orElse(state));
            }
        }
    }

    @Test
    void acceptedTransitionProducesANewVersionedSnapshot() {
        DeviceStateSnapshot idle = snapshotIn(DeviceState.IDLE);

        BatteryTransitionResult result = service.evaluate(idle, BatteryEvent.START_CHARGING, NOW, "Surplus generation");

        assertThat(result.accepted()).isTrue();
        assertThat(result.snapshot().currentState()).isEqualTo(DeviceState.CHARGING);
        assertThat(result.snapshot().previousState()).isEqualTo(DeviceState.IDLE);
        assertThat(result.snapshot().stateVersion()).isEqualTo(idle.stateVersion() + 1);
        assertThat(result.snapshot().changedAt()).isEqualTo(NOW);
        assertThat(result.snapshot().reason()).isEqualTo("Surplus generation");
        assertThat(result.snapshot().batteryPercent()).isEqualTo(idle.batteryPercent());
        assertThat(result.message()).contains("IDLE").contains("CHARGING");
    }

    @Test
    void rejectedEventReturnsTheOriginalSnapshotUntouched() {
        DeviceStateSnapshot faulted = snapshotIn(DeviceState.FAULT);

        BatteryTransitionResult result = service.evaluate(faulted, BatteryEvent.START_CHARGING, NOW, "Try to charge");

        assertThat(result.accepted()).isFalse();
        assertThat(result.snapshot()).isSameAs(faulted);
        assertThat(result.to()).isEqualTo(DeviceState.FAULT);
        assertThat(result.message()).contains("START_CHARGING").contains("FAULT");
    }

    @Test
    void walksAFullLifecycleThroughFaultAndExplicitReset() {
        DeviceStateSnapshot snapshot = snapshotIn(DeviceState.IDLE);
        BatteryEvent[] sequence = {
                BatteryEvent.START_CHARGING, BatteryEvent.START_DISCHARGING, BatteryEvent.FAULT_DETECTED,
                BatteryEvent.GO_IDLE, BatteryEvent.RESET
        };
        DeviceState[] expectedStates = {
                DeviceState.CHARGING, DeviceState.DISCHARGING, DeviceState.FAULT,
                DeviceState.FAULT, DeviceState.IDLE
        };
        boolean[] expectedAccepted = {true, true, true, false, true};

        for (int step = 0; step < sequence.length; step++) {
            BatteryTransitionResult result = service.evaluate(snapshot, sequence[step], NOW.plusSeconds(step), "step " + step);
            assertThat(result.accepted()).as("step %d accepted", step).isEqualTo(expectedAccepted[step]);
            assertThat(result.snapshot().currentState()).as("step %d state", step).isEqualTo(expectedStates[step]);
            snapshot = result.snapshot();
        }

        assertThat(snapshot.stateVersion()).isEqualTo(1L + 4);
    }

    @Test
    void keepsConcurrentEvaluationsIsolatedFromEachOther() throws Exception {
        int evaluations = 400;
        List<Future<Boolean>> outcomes = new ArrayList<>();
        DeviceState[] states = DeviceState.values();
        BatteryEvent[] events = BatteryEvent.values();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < evaluations; i++) {
                DeviceState state = states[i % states.length];
                BatteryEvent event = events[i % events.length];
                outcomes.add(executor.submit(() -> {
                    BatteryTransitionResult result = service.evaluate(snapshotIn(state), event, NOW, "concurrent");
                    Optional<DeviceState> expected = BatteryTransitionTable.targetFor(state, event);
                    return result.accepted() == expected.isPresent() && result.to() == expected.orElse(state);
                }));
            }
            for (Future<Boolean> outcome : outcomes) {
                assertThat(outcome.get()).isTrue();
            }
        }
    }

    @Test
    void rejectsInvalidArguments() {
        DeviceStateSnapshot idle = snapshotIn(DeviceState.IDLE);

        assertThatThrownBy(() -> service.evaluate(null, BatteryEvent.RESET, NOW, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.evaluate(idle, null, NOW, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.evaluate(idle, BatteryEvent.RESET, null, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.evaluate(idle, BatteryEvent.RESET, NOW, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static DeviceStateSnapshot snapshotIn(DeviceState state) {
        return new DeviceStateSnapshot("battery-zone-a-001", state, null, SEEDED_AT,
                "Initial standby", 1L, 0.0, 1.2, 78.5, 28.4, SEEDED_AT);
    }
}
