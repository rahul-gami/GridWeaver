package com.gridweaver.websocket;

import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.dashboard.DashboardSummary;
import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceState;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class DeviceUpdatePublisher {
    private final SimpMessagingTemplate messagingTemplate;
    private final DeviceRegistry registry;
    private final GridWeaverProperties properties;
    private final Clock clock;

    public DeviceUpdatePublisher(SimpMessagingTemplate messagingTemplate, DeviceRegistry registry,
                                 GridWeaverProperties properties, Clock clock) {
        this.messagingTemplate = messagingTemplate;
        this.registry = registry;
        this.properties = properties;
        this.clock = clock;
    }

    public void publishDeviceUpdate() {
        List<DeviceRecord> devices = registry.findAll(null, null, null, null);
        Instant timestamp = Instant.now(clock);
        messagingTemplate.convertAndSend("/topic/devices",
                new DeviceUpdateMessage(devices, timestamp));
        messagingTemplate.convertAndSend("/topic/dashboard", buildDashboardSummary(devices, timestamp));
    }

    private DashboardSummary buildDashboardSummary(List<DeviceRecord> devices, Instant timestamp) {
        double generationKw = 0.0;
        double consumptionKw = 0.0;
        Map<String, Long> states = new LinkedHashMap<>();
        Map<String, Long> zones = new LinkedHashMap<>();
        for (DeviceState state : DeviceState.values()) {
            states.put(state.name(), 0L);
        }
        for (DeviceRecord record : devices) {
            generationKw += record.status().generationKw();
            consumptionKw += record.status().consumptionKw();
            states.merge(record.status().currentState().name(), 1L, Long::sum);
            zones.merge(record.device().zoneId(), 1L, Long::sum);
        }
        return new DashboardSummary(
                properties.environmentMode(),
                devices.size(),
                states,
                zones,
                round(generationKw),
                round(consumptionKw),
                round(generationKw - consumptionKw),
                timestamp
        );
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public record DeviceUpdateMessage(List<DeviceRecord> devices, Instant timestamp) {
    }
}
