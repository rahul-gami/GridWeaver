package com.gridweaver.dashboard;

import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceState;
import com.gridweaver.device.DeviceType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DashboardController {
    private final DeviceRegistry registry;
    private final GridWeaverProperties properties;
    private final Clock clock;

    public DashboardController(DeviceRegistry registry, GridWeaverProperties properties, Clock clock) {
        this.registry = registry;
        this.properties = properties;
        this.clock = clock;
    }

    @GetMapping("/dashboard/summary")
    public DashboardSummary summary() {
        double generationKw = 0.0;
        double consumptionKw = 0.0;
        Map<String, Long> states = new LinkedHashMap<>();
        EnumMap<DeviceState, Long> counts = new EnumMap<>(registry.countByState());
        for (Map.Entry<DeviceState, Long> entry : counts.entrySet()) {
            states.put(entry.getKey().name(), entry.getValue());
        }
        for (DeviceRecord record : registry.findAll(null, null, null, null)) {
            generationKw += record.status().generationKw();
            consumptionKw += record.status().consumptionKw();
        }
        return new DashboardSummary(
                properties.environmentMode(),
                registry.count(),
                states,
                new LinkedHashMap<>(registry.countByZone()),
                round(generationKw),
                round(consumptionKw),
                round(generationKw - consumptionKw),
                Instant.now(clock)
        );
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
