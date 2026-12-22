package com.gridweaver.dashboard;

import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@RestController
@RequestMapping("/api/zones")
public class ZoneController {
    private final DeviceRegistry registry;
    private final Clock clock;

    public ZoneController(DeviceRegistry registry, Clock clock) {
        this.registry = registry;
        this.clock = clock;
    }

    @GetMapping
    public List<ZoneMetrics> zones() {
        Map<String, List<DeviceRecord>> grouped = new TreeMap<>();
        for (DeviceRecord record : registry.findAll(null, null, null, null)) {
            grouped.computeIfAbsent(record.device().zoneId(), ignored -> new ArrayList<>()).add(record);
        }
        Instant measuredAt = Instant.now(clock);
        List<ZoneMetrics> response = new ArrayList<>();
        for (Map.Entry<String, List<DeviceRecord>> entry : grouped.entrySet()) {
            int solar = 0;
            int battery = 0;
            double generation = 0.0;
            double consumption = 0.0;
            for (DeviceRecord record : entry.getValue()) {
                if (record.device().deviceType() == DeviceType.SOLAR) solar++;
                if (record.device().deviceType() == DeviceType.BATTERY) battery++;
                generation += record.status().generationKw();
                consumption += record.status().consumptionKw();
            }
            double balance = generation - consumption;
            response.add(new ZoneMetrics(entry.getKey(), entry.getValue().size(), solar, battery,
                    round(generation), round(consumption), round(Math.max(0, balance)),
                    round(Math.max(0, -balance)), measuredAt));
        }
        response.sort(Comparator.comparing(ZoneMetrics::zoneId));
        return List.copyOf(response);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
