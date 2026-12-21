package com.gridweaver.battery;

import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceStateSnapshot;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.time.Instant;

/** Applies telemetry-driven battery decisions atomically against the registry's authoritative snapshot. */
@Service
public class BatteryTelemetryService {
    private final DeviceRegistry registry;
    private final BatteryProperties properties;
    private final BatteryStateMachineService stateMachine;
    private final BatteryAuditService audit;
    private final Clock clock;

    public BatteryTelemetryService(DeviceRegistry registry, BatteryProperties properties,
                                   BatteryStateMachineService stateMachine, BatteryAuditService audit, Clock clock) {
        this.registry = registry; this.properties = properties; this.stateMachine = stateMachine;
        this.audit = audit; this.clock = clock;
    }

    public DeviceRecord evaluate(String deviceId) {
        return registry.updateSnapshot(deviceId, current -> {
            BatteryTelemetryDecision decision = BatteryTelemetryDecision.evaluate(current, properties);
            if (decision == null) return current;
            Instant now = Instant.now(clock);
            BatteryTransitionResult result = stateMachine.evaluate(current, decision.event(), now, decision.reason());
            audit.record(deviceId, decision.event(), current, result.snapshot(), result.accepted(),
                    result.message() + "; " + decision.reason(), now);
            return result.snapshot();
        });
    }

    public DeviceRecord reset(String deviceId) {
        return registry.updateSnapshot(deviceId, current -> {
            Instant now = Instant.now(clock);
            BatteryTransitionResult result = stateMachine.evaluate(current, BatteryEvent.RESET, now,
                    "Operator requested explicit fault reset");
            audit.record(deviceId, BatteryEvent.RESET, current, result.snapshot(), result.accepted(), result.message(), now);
            if (!result.accepted()) throw new IllegalArgumentException("Battery is not in FAULT; reset was rejected");
            return result.snapshot();
        });
    }
}
