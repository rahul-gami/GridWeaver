package com.gridweaver.ingestion;

import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.device.Device;
import com.gridweaver.device.DeviceRecord;
import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceType;
import com.gridweaver.battery.BatteryTelemetryService;
import com.gridweaver.messaging.TelemetryKafkaPublisher;
import com.gridweaver.websocket.DeviceUpdatePublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Validates and applies simulated telemetry to the backend-owned device registry.
 *
 * <p>Battery telemetry is additionally evaluated by the battery guard service after the telemetry snapshot is
 * applied. Solar telemetry only refreshes its measurement fields.</p>
 */
@Service
public class TelemetryIngestionService {

    private static final String APPLIED = "APPLIED";
    private static final int DEDUP_CAPACITY = 10_000;
    private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();
    private final Deque<String> processedEventOrder = new ArrayDeque<>(DEDUP_CAPACITY);

    private final DeviceRegistry registry;
    private final GridWeaverProperties properties;
    private final Clock clock;
    private final BatteryTelemetryService batteryTelemetry;
    private final TelemetryKafkaPublisher kafkaPublisher;
    private final DeviceUpdatePublisher deviceUpdatePublisher;

    @Autowired
    public TelemetryIngestionService(DeviceRegistry registry, GridWeaverProperties properties,
                                     Clock clock, BatteryTelemetryService batteryTelemetry,
                                     ObjectProvider<TelemetryKafkaPublisher> kafkaPublisherProvider,
                                     ObjectProvider<DeviceUpdatePublisher> deviceUpdatePublisherProvider) {
        this.registry = registry;
        this.properties = properties;
        this.clock = clock;
        this.batteryTelemetry = batteryTelemetry;
        this.kafkaPublisher = kafkaPublisherProvider.getIfAvailable();
        this.deviceUpdatePublisher = deviceUpdatePublisherProvider.getIfAvailable();
    }

    /** Lightweight constructor retained for focused ingestion unit tests without a Spring state-machine context. */
    public TelemetryIngestionService(DeviceRegistry registry, GridWeaverProperties properties, Clock clock) {
        this.registry = registry; this.properties = properties; this.clock = clock;
        this.batteryTelemetry = null; this.kafkaPublisher = null; this.deviceUpdatePublisher = null;
    }

    public synchronized TelemetryIngestionResponse ingest(TelemetryIngestionRequest telemetry) {
        return ingest(telemetry, true);
    }

    /** Kafka consumer entry point. It applies the event once but does not publish it again. */
    public synchronized TelemetryIngestionResponse ingestFromKafka(TelemetryIngestionRequest telemetry) {
        return ingest(telemetry, false);
    }

    private TelemetryIngestionResponse ingest(TelemetryIngestionRequest telemetry, boolean publishToKafka) {
        if (telemetry == null) {
            throw new IllegalArgumentException("telemetry payload must not be null");
        }

        DeviceRecord existing = registry.getById(telemetry.deviceId());
        validateDeviceCompatibility(existing.device(), telemetry);
        reserveEventId(telemetry.eventId());
        if (!publishToKafka && telemetry.occurredAt().isBefore(existing.status().lastTelemetryAt())) {
            throw new StaleTelemetryException(
                    telemetry.eventId(),
                    telemetry.deviceId(),
                    telemetry.occurredAt(),
                    existing.status().lastTelemetryAt()
            );
        }

        DeviceRecord updated = registry.updateSnapshot(existing.device().deviceId(), current -> current.withTelemetry(
                telemetry.occurredAt(),
                telemetry.generationKw(),
                telemetry.consumptionKw(),
                telemetry.batteryPercent(),
                telemetry.temperatureC()
        ));
        if (batteryTelemetry != null && existing.device().deviceType() == DeviceType.BATTERY) {
            updated = batteryTelemetry.evaluate(existing.device().deviceId());
        }
        Instant processedAt = Instant.now(clock);

        if (publishToKafka && kafkaPublisher != null) {
            kafkaPublisher.publish(telemetry);
        }
        if (deviceUpdatePublisher != null) {
            deviceUpdatePublisher.publishDeviceUpdate();
        }

        return new TelemetryIngestionResponse(
                properties.environmentMode(),
                APPLIED,
                telemetry.eventId(),
                updated.device().deviceId(),
                updated.device().zoneId(),
                telemetry.eventType(),
                telemetry.occurredAt(),
                processedAt,
                updated.status()
        );
    }

    private static void validateDeviceCompatibility(Device device, TelemetryIngestionRequest telemetry) {
        if (!device.enabled()) {
            throw new IllegalArgumentException("Telemetry cannot be accepted for disabled device: " + device.deviceId());
        }
        if (!device.zoneId().equalsIgnoreCase(telemetry.zoneId())) {
            throw new IllegalArgumentException("Telemetry zoneId does not match registered device zone");
        }
        if (telemetry.eventType() == null || telemetry.eventType().expectedDeviceType() != device.deviceType()) {
            throw new IllegalArgumentException("Telemetry eventType does not match registered device type");
        }
        if (device.deviceType() == DeviceType.BATTERY && telemetry.batteryPercent() == null) {
            throw new IllegalArgumentException("batteryPercent is required for BATTERY telemetry");
        }
        if (device.deviceType() == DeviceType.SOLAR && telemetry.batteryPercent() != null) {
            throw new IllegalArgumentException("batteryPercent must be omitted for SOLAR telemetry");
        }
    }

    private synchronized void reserveEventId(String eventId) {
        if (eventId == null) {
            return;
        }
        if (!processedEventIds.add(eventId)) {
            throw new IllegalStateException("Duplicate telemetry eventId: " + eventId);
        }
        processedEventOrder.addLast(eventId);
        while (processedEventOrder.size() > DEDUP_CAPACITY) {
            processedEventIds.remove(processedEventOrder.removeFirst());
        }
    }
}
