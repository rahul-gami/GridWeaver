package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceStateSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.StateMachineEventResult;
import org.springframework.statemachine.StateMachineEventResult.ResultType;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.statemachine.support.DefaultStateMachineContext;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

/**
 * Evaluates one battery event against the Spring State Machine.
 *
 * <p>The service is stateless. For each call it creates a machine from the factory, restores it to the state held
 * in the supplied snapshot, sends the event, reads the resulting state and stops the machine. The registry
 * remains the authoritative store of device state; the machine only decides whether a transition is legal.</p>
 *
 * <p>Creating a machine per evaluation is simple and thread-safe, but it has a cost. Day 11 and Day 12 measure
 * that cost under load before the machine is wired into the telemetry path.</p>
 */
@Service
public class BatteryStateMachineService {

    private static final Logger log = LoggerFactory.getLogger(BatteryStateMachineService.class);

    private final StateMachineFactory<DeviceState, BatteryEvent> factory;

    public BatteryStateMachineService(StateMachineFactory<DeviceState, BatteryEvent> factory) {
        this.factory = factory;
    }

    /**
     * Applies {@code event} to the battery described by {@code current}.
     *
     * @param current    the battery's current snapshot (its {@code currentState} is the starting state)
     * @param event      the event to evaluate
     * @param occurredAt time to record on an accepted transition
     * @param reason     why the event was raised, recorded on an accepted transition
     */
    public BatteryTransitionResult evaluate(
            DeviceStateSnapshot current,
            BatteryEvent event,
            Instant occurredAt,
            String reason
    ) {
        if (current == null || event == null || occurredAt == null) {
            throw new IllegalArgumentException("current, event and occurredAt must not be null");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }

        DeviceState from = current.currentState();
        StateMachine<DeviceState, BatteryEvent> machine = factory.getStateMachine(current.deviceId());
        DeviceState to;
        boolean accepted;
        try {
            DefaultStateMachineContext<DeviceState, BatteryEvent> restoredState =
                    new DefaultStateMachineContext<DeviceState, BatteryEvent>(from, null, null, null);
            machine.getStateMachineAccessor().doWithAllRegions(
                    access -> access.resetStateMachineReactively(restoredState).block());
            machine.startReactively().block();

            List<StateMachineEventResult<DeviceState, BatteryEvent>> results = machine
                    .sendEventCollect(Mono.just(MessageBuilder.withPayload(event).build()))
                    .block();

            accepted = results != null
                    && results.stream().anyMatch(result -> result.getResultType() == ResultType.ACCEPTED);
            to = machine.getState().getId();
        } finally {
            machine.stopReactively().block();
        }

        if (!accepted || to == from) {
            String message = event + " is not allowed while " + from;
            log.debug("Battery {} rejected: {}", current.deviceId(), message);
            return new BatteryTransitionResult(false, from, from, event, current, message);
        }

        DeviceStateSnapshot updated = current.withTransition(to, occurredAt, reason);
        String message = from + " -> " + to + " on " + event;
        log.info("Battery {} transition {} (version {}): {}", current.deviceId(), message,
                updated.stateVersion(), reason);
        return new BatteryTransitionResult(true, from, to, event, updated, message);
    }
}
