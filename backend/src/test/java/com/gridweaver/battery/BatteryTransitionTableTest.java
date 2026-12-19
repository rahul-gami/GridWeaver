package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BatteryTransitionTableTest {

    @Test
    void listsExactlyTheDocumentedTenTransitions() {
        assertThat(BatteryTransitionTable.all()).hasSize(10);
    }

    @Test
    void hasNoDuplicateSourceEventPairs() {
        Set<String> seen = new HashSet<>();
        for (BatteryTransition transition : BatteryTransitionTable.all()) {
            assertThat(seen.add(transition.source() + "/" + transition.event()))
                    .as("duplicate pair %s/%s", transition.source(), transition.event())
                    .isTrue();
        }
    }

    @Test
    void acceptsFaultDetectedFromEveryNonFaultState() {
        for (DeviceState state : DeviceState.values()) {
            Optional<DeviceState> target = BatteryTransitionTable.targetFor(state, BatteryEvent.FAULT_DETECTED);
            if (state == DeviceState.FAULT) {
                assertThat(target).isEmpty();
            } else {
                assertThat(target).contains(DeviceState.FAULT);
            }
        }
    }

    @Test
    void leavesFaultOnlyThroughAnExplicitReset() {
        for (BatteryEvent event : BatteryEvent.values()) {
            Optional<DeviceState> target = BatteryTransitionTable.targetFor(DeviceState.FAULT, event);
            if (event == BatteryEvent.RESET) {
                assertThat(target).contains(DeviceState.IDLE);
            } else {
                assertThat(target).as("event %s must not leave FAULT", event).isEmpty();
            }
        }
    }

    @Test
    void acceptsResetOnlyWhileFaulted() {
        for (DeviceState state : List.of(DeviceState.IDLE, DeviceState.CHARGING, DeviceState.DISCHARGING)) {
            assertThat(BatteryTransitionTable.targetFor(state, BatteryEvent.RESET)).isEmpty();
        }
    }

    @Test
    void rejectsAnEventThatRepeatsTheCurrentState() {
        assertThat(BatteryTransitionTable.targetFor(DeviceState.CHARGING, BatteryEvent.START_CHARGING)).isEmpty();
        assertThat(BatteryTransitionTable.targetFor(DeviceState.DISCHARGING, BatteryEvent.START_DISCHARGING)).isEmpty();
        assertThat(BatteryTransitionTable.targetFor(DeviceState.IDLE, BatteryEvent.GO_IDLE)).isEmpty();
    }

    @Test
    void allowsDirectSwitchBetweenChargingAndDischarging() {
        assertThat(BatteryTransitionTable.targetFor(DeviceState.CHARGING, BatteryEvent.START_DISCHARGING))
                .contains(DeviceState.DISCHARGING);
        assertThat(BatteryTransitionTable.targetFor(DeviceState.DISCHARGING, BatteryEvent.START_CHARGING))
                .contains(DeviceState.CHARGING);
    }

    @Test
    void makesEveryStateReachableFromIdle() {
        Set<DeviceState> reachable = new HashSet<>(Set.of(DeviceState.IDLE));
        boolean grew = true;
        while (grew) {
            grew = false;
            for (BatteryTransition transition : BatteryTransitionTable.all()) {
                if (reachable.contains(transition.source()) && reachable.add(transition.target())) {
                    grew = true;
                }
            }
        }
        assertThat(reachable).containsExactlyInAnyOrder(DeviceState.values());
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> BatteryTransitionTable.targetFor(null, BatteryEvent.RESET))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BatteryTransitionTable.targetFor(DeviceState.IDLE, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void givesEveryTransitionADescription() {
        for (BatteryTransition transition : BatteryTransitionTable.all()) {
            assertThat(transition.description()).isNotBlank();
        }
    }
}
