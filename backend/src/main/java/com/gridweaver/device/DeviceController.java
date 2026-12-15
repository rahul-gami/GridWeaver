package com.gridweaver.device;

import com.gridweaver.config.GridWeaverProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Exposes read-only endpoints for inspecting simulated solar and battery devices.
 */
@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceRegistry registry;
    private final GridWeaverProperties properties;
    private final Clock clock;

    public DeviceController(
            DeviceRegistry registry,
            GridWeaverProperties properties,
            Clock clock
    ) {
        this.registry = registry;
        this.properties = properties;
        this.clock = clock;
    }

    @GetMapping
    public DeviceListResponse listDevices(
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String zone,
            @RequestParam(required = false) DeviceType type,
            @RequestParam(required = false) DeviceState state,
            @RequestParam(required = false) String search
    ) {
        String effectiveZone = (zoneId != null && !zoneId.isBlank()) ? zoneId : zone;
        List<DeviceRecord> devices = registry.findAll(effectiveZone, type, state, search);
        return new DeviceListResponse(
                properties.environmentMode(),
                devices.size(),
                Instant.now(clock),
                devices
        );
    }

    @GetMapping("/{deviceId}")
    public DeviceDetailResponse getDevice(@PathVariable String deviceId) {
        DeviceRecord record = registry.getById(deviceId);
        return new DeviceDetailResponse(
                properties.environmentMode(),
                Instant.now(clock),
                record.device(),
                record.status()
        );
    }
}
