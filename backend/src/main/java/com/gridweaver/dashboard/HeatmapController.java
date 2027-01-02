package com.gridweaver.dashboard;

import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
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
@RequestMapping("/api/dashboard")
public class HeatmapController {
    private final DeviceRegistry registry;
    private final Clock clock;

    public HeatmapController(DeviceRegistry registry, Clock clock) {
        this.registry = registry;
        this.clock = clock;
    }

    @GetMapping("/heatmap")
    public HeatmapResponse heatmap() {
        Map<String, HeatmapAccumulator> zones = new TreeMap<>();
        for (DeviceRecord record : registry.findAll(null, null, null, null)) {
            HeatmapAccumulator zone = zones.computeIfAbsent(record.device().zoneId(),
                    ignored -> new HeatmapAccumulator(record.device().zoneId(),
                            record.device().latitude(), record.device().longitude()));
            zone.generation += record.status().generationKw();
            zone.consumption += record.status().consumptionKw();
        }
        List<HeatmapZone> data = new ArrayList<>();
        for (HeatmapAccumulator zone : zones.values()) {
            double intensity = Math.max(zone.generation, zone.consumption);
            String level = intensity >= 20 ? "HIGH" : intensity >= 10 ? "MEDIUM" : "LOW";
            data.add(new HeatmapZone(zone.zoneId, zone.latitude, zone.longitude, round(zone.generation),
                    round(zone.consumption), round(intensity), level));
        }
        data.sort(Comparator.comparing(HeatmapZone::zoneId));
        return new HeatmapResponse("SIMULATED", "kW", List.copyOf(data), Instant.now(clock));
    }

    private static final class HeatmapAccumulator {
        private final String zoneId;
        private final double latitude;
        private final double longitude;
        private double generation;
        private double consumption;

        private HeatmapAccumulator(String zoneId, double latitude, double longitude) {
            this.zoneId = zoneId;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public record HeatmapZone(String zoneId, double latitude, double longitude, double generationKw,
                              double consumptionKw, double intensityKw, String level) {
    }

    public record HeatmapResponse(String dataMode, String unit, List<HeatmapZone> zones, Instant measuredAt) {
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
