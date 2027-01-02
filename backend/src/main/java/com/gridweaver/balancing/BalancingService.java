package com.gridweaver.balancing;

import com.gridweaver.dashboard.ZoneMetrics;
import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceType;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class BalancingService {
    private final DeviceRegistry registry;
    private final BalancingProperties properties;
    private final BalancingAuditService audit;
    private final Clock clock;

    public BalancingService(DeviceRegistry registry, BalancingProperties properties,
                            BalancingAuditService audit, Clock clock) {
        this.registry = registry;
        this.properties = properties;
        this.audit = audit;
        this.clock = clock;
    }

    public RegionalBalancingSummary balance() {
        Map<String, ZoneBalance> balances = new TreeMap<>();
        for (DeviceRecord record : registry.findAll(null, null, null, null)) {
            ZoneBalance zone = balances.computeIfAbsent(record.device().zoneId(), ZoneBalance::new);
            zone.deviceCount++;
            if (record.device().deviceType() == DeviceType.SOLAR) zone.solarCount++;
            if (record.device().deviceType() == DeviceType.BATTERY) zone.batteryCount++;
            zone.generation += record.status().generationKw();
            zone.consumption += record.status().consumptionKw();
        }

        List<ZoneMetrics> zones = balances.values().stream()
                .map(zone -> zone.toMetrics(Instant.now(clock)))
                .sorted(Comparator.comparing(ZoneMetrics::zoneId))
                .toList();
        List<ZoneBalance> surplus = balances.values().stream()
                .filter(zone -> zone.generation - zone.consumption >= properties.minimumSurplusKw())
                .sorted(Comparator.comparingDouble(ZoneBalance::net).reversed())
                .toList();
        List<ZoneBalance> deficit = balances.values().stream()
                .filter(zone -> zone.consumption - zone.generation >= properties.minimumSurplusKw())
                .sorted(Comparator.comparingDouble(ZoneBalance::net))
                .toList();

        List<BalancingDecision> decisions = new ArrayList<>();
        int sourceIndex = 0;
        int targetIndex = 0;
        while (sourceIndex < surplus.size() && targetIndex < deficit.size()) {
            ZoneBalance source = surplus.get(sourceIndex);
            ZoneBalance target = deficit.get(targetIndex);
            double available = source.net();
            double needed = -target.net();
            double approved = Math.min(available, needed);
            approved = Math.min(approved, properties.defaultTransferLimitKw());
            Instant now = Instant.now(clock);
            String reason = approved > 0
                    ? "Deterministic surplus-to-deficit transfer"
                    : "No transferable surplus or deficit";
            BalancingDecision decision = new BalancingDecision(source.zoneId, target.zoneId,
                    round(approved), round(approved), approved > 0, reason, now);
            decisions.add(decision);
            audit.record(decision);
            source.generation -= approved;
            target.consumption -= approved;
            if (source.net() < properties.minimumSurplusKw()) sourceIndex++;
            if (target.net() > -properties.minimumSurplusKw()) targetIndex++;
        }
        return new RegionalBalancingSummary(round(balances.values().stream().mapToDouble(ZoneBalance::net).sum()),
                properties.defaultTransferLimitKw(), zones, List.copyOf(decisions), Instant.now(clock));
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static final class ZoneBalance {
        private final String zoneId;
        private int deviceCount;
        private int solarCount;
        private int batteryCount;
        private double generation;
        private double consumption;

        private ZoneBalance(String zoneId) {
            this.zoneId = zoneId;
        }

        private double net() {
            return generation - consumption;
        }

        private ZoneMetrics toMetrics(Instant measuredAt) {
            double balance = net();
            return new ZoneMetrics(zoneId, deviceCount, solarCount, batteryCount, round(generation),
                    round(consumption), round(Math.max(0, balance)), round(Math.max(0, -balance)), measuredAt);
        }
    }
}
