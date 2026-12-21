package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceStateSnapshot;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;

class BatteryAuditServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-23T00:00:00Z");
    @Test void recordsOrderedImmutableAuditEntries() {
        BatteryAuditService audit = new BatteryAuditService();
        DeviceStateSnapshot before = snapshot(DeviceState.IDLE, 1);
        DeviceStateSnapshot after = before.withTransition(DeviceState.CHARGING, NOW, "surplus");
        audit.record(before.deviceId(), BatteryEvent.START_CHARGING, before, after, true, "surplus", NOW);
        var result = audit.recent(10);
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().sequence()).isEqualTo(1);
        assertThat(result.getFirst().previousState()).isEqualTo(DeviceState.IDLE);
        assertThat(result.getFirst().resultingState()).isEqualTo(DeviceState.CHARGING);
        assertThat(result.getFirst().stateVersion()).isEqualTo(2);
    }
    @Test void appliesRequestedLimitAndCapsItAtFiveHundred() {
        BatteryAuditService audit = new BatteryAuditService();
        DeviceStateSnapshot snapshot = snapshot(DeviceState.IDLE, 1);
        for (int i = 0; i < 510; i++) audit.record(snapshot.deviceId(), BatteryEvent.FAULT_DETECTED,
                snapshot, snapshot, false, "rejected", NOW);
        assertThat(audit.recent(10)).hasSize(10);
        assertThat(audit.recent(900)).hasSize(500);
    }
    private static DeviceStateSnapshot snapshot(DeviceState state, long version) {
        return new DeviceStateSnapshot("battery-audit-01", state, null, NOW, "test", version,
                0, 0, 50.0, 25, NOW);
    }
}
