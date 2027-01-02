package com.gridweaver.balancing;

import com.gridweaver.device.Device;
import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceStateSnapshot;
import com.gridweaver.device.DeviceType;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class BalancingServiceTest {
    private static final Instant NOW = Instant.parse("2027-01-02T09:00:00Z");

    @Test
    void createsDeterministicTransferFromSurplusToDeficit() {
        DeviceRegistry registry = new DeviceRegistry();
        registry.register(device("solar-a", "zone-a", DeviceType.SOLAR), snapshot("solar-a", 40, 1));
        registry.register(device("battery-b", "zone-b", DeviceType.BATTERY), snapshot("battery-b", 0, 30));

        BalancingProperties properties = new BalancingProperties(25, 0.1);
        BalancingAuditService audit = new BalancingAuditService();
        BalancingService service = new BalancingService(registry, properties, audit,
                Clock.fixed(NOW, ZoneOffset.UTC));

        RegionalBalancingSummary summary = service.balance();

        assertThat(summary.decisions()).hasSize(2);
        assertThat(summary.decisions().getFirst().sourceZoneId()).isEqualTo("zone-a");
        assertThat(summary.decisions().getFirst().targetZoneId()).isEqualTo("zone-b");
        assertThat(summary.decisions().getFirst().approvedKw()).isEqualTo(25);
        assertThat(summary.decisions().getFirst().accepted()).isTrue();
        assertThat(summary.decisions().get(1).approvedKw()).isEqualTo(5);
        assertThat(audit.recent(10)).hasSize(2);
    }

    private static Device device(String id, String zone, DeviceType type) {
        return new Device(id, type, zone, 12.97, 77.59, true, NOW);
    }

    private static DeviceStateSnapshot snapshot(String id, double generation, double consumption) {
        return new DeviceStateSnapshot(id, DeviceState.IDLE, null, NOW, "Test", 1,
                generation, consumption, null, 30, NOW);
    }
}
