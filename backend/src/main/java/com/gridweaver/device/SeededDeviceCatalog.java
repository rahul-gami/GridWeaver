package com.gridweaver.device;

import com.gridweaver.config.GridWeaverProperties;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Seeds a deterministic fleet of simulated solar and battery devices across four demo grid zones.
 */
@Component
public class SeededDeviceCatalog {

    private static final Logger log = LoggerFactory.getLogger(SeededDeviceCatalog.class);

    private final DeviceRegistry registry;
    private final GridWeaverProperties properties;
    private final Clock clock;

    public SeededDeviceCatalog(
            DeviceRegistry registry,
            GridWeaverProperties properties,
            Clock clock
    ) {
        this.registry = registry;
        this.properties = properties;
        this.clock = clock;
    }

    @PostConstruct
    public void initializeSeededDevices() {
        if (!properties.devices().seedEnabled()) {
            log.info("Simulated device seeding disabled via configuration");
            return;
        }
        seedDefaults();
    }

    public int seedDefaults() {
        Instant now = Instant.now(clock);
        List<SeedSpec> specs = defaultSpecs();
        for (SeedSpec spec : specs) {
            Device device = new Device(
                    spec.deviceId(),
                    spec.deviceType(),
                    spec.zoneId(),
                    spec.latitude(),
                    spec.longitude(),
                    spec.enabled(),
                    now
            );
            DeviceStateSnapshot status = new DeviceStateSnapshot(
                    spec.deviceId(),
                    spec.initialState(),
                    null,
                    now,
                    spec.reason(),
                    1L,
                    spec.generationKw(),
                    spec.consumptionKw(),
                    spec.batteryPercent(),
                    spec.temperatureC(),
                    now
            );
            registry.registerIfAbsent(device, status);
        }
        log.info("Seeded {} simulated GridWeaver devices across {} zones",
                registry.count(), registry.countByZone().size());
        return registry.count();
    }

    private static List<SeedSpec> defaultSpecs() {
        return List.of(
                // Zone A — North Ridge (high solar surplus baseline)
                solar("solar-zone-a-001", "zone-a", 13.0185, 77.5712, 8.4, 0.2, 31.4, "Simulated baseline irradiance"),
                solar("solar-zone-a-002", "zone-a", 13.0210, 77.5805, 7.9, 0.2, 30.8, "Simulated baseline irradiance"),
                solar("solar-zone-a-003", "zone-a", 13.0142, 77.5890, 9.1, 0.3, 32.1, "Simulated baseline irradiance"),
                battery("battery-zone-a-001", "zone-a", 13.0160, 77.5750, true, DeviceState.IDLE, 0.0, 1.2, 78.5, 28.4, "Simulated initial standby state"),
                battery("battery-zone-a-002", "zone-a", 13.0195, 77.5842, true, DeviceState.CHARGING, 0.0, 3.8, 64.0, 29.7, "Simulated solar surplus charge"),
                battery("battery-zone-a-003", "zone-a", 13.0128, 77.5798, true, DeviceState.CHARGING, 0.0, 4.1, 52.5, 30.2, "Simulated solar surplus charge"),

                // Zone B — Central Metro (balanced load baseline)
                solar("solar-zone-b-001", "zone-b", 12.9762, 77.5901, 5.6, 0.3, 33.0, "Simulated urban rooftop output"),
                solar("solar-zone-b-002", "zone-b", 12.9718, 77.5994, 6.2, 0.2, 32.5, "Simulated urban rooftop output"),
                solar("solar-zone-b-003", "zone-b", 12.9680, 77.5865, 4.9, 0.3, 31.9, "Simulated urban rooftop output"),
                battery("battery-zone-b-001", "zone-b", 12.9740, 77.5945, true, DeviceState.IDLE, 0.0, 1.5, 71.0, 29.1, "Simulated grid-balanced standby"),
                battery("battery-zone-b-002", "zone-b", 12.9702, 77.6020, true, DeviceState.DISCHARGING, 3.2, 0.4, 68.5, 31.5, "Simulated peak-shaving discharge"),
                battery("battery-zone-b-003", "zone-b", 12.9665, 77.5910, true, DeviceState.IDLE, 0.0, 1.1, 82.0, 28.0, "Simulated grid-balanced standby"),

                // Zone C — East Industrial (high consumption + simulated fault node)
                solar("solar-zone-c-001", "zone-c", 12.9795, 77.6380, 4.5, 0.4, 34.2, "Simulated industrial array output"),
                solar("solar-zone-c-002", "zone-c", 12.9735, 77.6462, 5.1, 0.4, 33.8, "Simulated industrial array output"),
                solar("solar-zone-c-003", "zone-c", 12.9690, 77.6325, 3.8, 0.3, 33.1, "Simulated industrial array output"),
                battery("battery-zone-c-001", "zone-c", 12.9768, 77.6410, true, DeviceState.DISCHARGING, 4.8, 0.5, 59.0, 32.4, "Simulated zone deficit support"),
                battery("battery-zone-c-002", "zone-c", 12.9712, 77.6495, true, DeviceState.DISCHARGING, 4.2, 0.5, 46.5, 33.0, "Simulated zone deficit support"),
                battery("battery-zone-c-003", "zone-c", 12.9678, 77.6370, true, DeviceState.FAULT, 0.0, 0.1, 38.0, 49.5, "Simulated thermal sensor fault — reset required"),

                // Zone D — Harbor South (mixed coastal residential baseline)
                solar("solar-zone-d-001", "zone-d", 12.9310, 77.5840, 6.8, 0.2, 30.4, "Simulated coastal array output"),
                solar("solar-zone-d-002", "zone-d", 12.9265, 77.5935, 7.1, 0.2, 30.1, "Simulated coastal array output"),
                solar("solar-zone-d-003", "zone-d", 12.9228, 77.6015, 6.4, 0.2, 29.8, "Simulated coastal array output"),
                battery("battery-zone-d-001", "zone-d", 12.9290, 77.5885, true, DeviceState.CHARGING, 0.0, 3.4, 73.5, 28.9, "Simulated coastal solar storage"),
                battery("battery-zone-d-002", "zone-d", 12.9248, 77.5975, true, DeviceState.IDLE, 0.0, 0.9, 85.0, 27.6, "Simulated standby above target"),
                battery("battery-zone-d-003", "zone-d", 12.9212, 77.5912, true, DeviceState.IDLE, 0.0, 1.0, 76.0, 28.2, "Simulated standby above target")
        );
    }

    private static SeedSpec solar(
            String deviceId,
            String zoneId,
            double latitude,
            double longitude,
            double generationKw,
            double consumptionKw,
            double temperatureC,
            String reason
    ) {
        return new SeedSpec(
                deviceId,
                DeviceType.SOLAR,
                zoneId,
                latitude,
                longitude,
                true,
                DeviceState.IDLE,
                generationKw,
                consumptionKw,
                null,
                temperatureC,
                reason
        );
    }

    private static SeedSpec battery(
            String deviceId,
            String zoneId,
            double latitude,
            double longitude,
            boolean enabled,
            DeviceState initialState,
            double generationKw,
            double consumptionKw,
            double batteryPercent,
            double temperatureC,
            String reason
    ) {
        return new SeedSpec(
                deviceId,
                DeviceType.BATTERY,
                zoneId,
                latitude,
                longitude,
                enabled,
                initialState,
                generationKw,
                consumptionKw,
                batteryPercent,
                temperatureC,
                reason
        );
    }

    private record SeedSpec(
            String deviceId,
            DeviceType deviceType,
            String zoneId,
            double latitude,
            double longitude,
            boolean enabled,
            DeviceState initialState,
            double generationKw,
            double consumptionKw,
            Double batteryPercent,
            double temperatureC,
            String reason
    ) {
    }
}
