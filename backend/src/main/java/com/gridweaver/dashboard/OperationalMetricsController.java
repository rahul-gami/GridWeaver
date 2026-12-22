package com.gridweaver.dashboard;

import com.gridweaver.battery.BatteryAuditService;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.simulator.SimulatorService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/metrics")
public class OperationalMetricsController {
    private final DeviceRegistry registry;
    private final SimulatorService simulatorService;
    private final BatteryAuditService auditService;
    private final Clock clock;

    public OperationalMetricsController(DeviceRegistry registry, SimulatorService simulatorService,
                                        BatteryAuditService auditService, Clock clock) {
        this.registry = registry;
        this.simulatorService = simulatorService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @GetMapping
    public Map<String, Object> metrics() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("registeredDevices", registry.count());
        response.put("auditEventCount", auditService.size());
        response.put("simulator", simulatorService.status());
        response.put("javaVersion", Runtime.version().toString());
        response.put("availableProcessors", Runtime.getRuntime().availableProcessors());
        response.put("timestamp", Instant.now(clock));
        return response;
    }
}
