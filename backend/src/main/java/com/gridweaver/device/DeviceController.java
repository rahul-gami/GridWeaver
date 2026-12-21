package com.gridweaver.device;

import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.battery.BatteryTelemetryService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Exposes simulated device inspection and explicit battery fault reset endpoints.
 */
@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceRegistry registry;
    private final GridWeaverProperties properties;
    private final Clock clock;
    private final BatteryTelemetryService batteryTelemetry;

    public DeviceController(
            DeviceRegistry registry,
            GridWeaverProperties properties,
            Clock clock, BatteryTelemetryService batteryTelemetry
    ) {
        this.registry = registry; this.properties = properties; this.clock = clock;
        this.batteryTelemetry = batteryTelemetry;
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

    @PostMapping("/{deviceId}/battery/reset")
    public DeviceDetailResponse resetBatteryFault(@PathVariable String deviceId) {
        DeviceRecord record = batteryTelemetry.reset(deviceId);
        return new DeviceDetailResponse(properties.environmentMode(), Instant.now(clock), record.device(), record.status());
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
