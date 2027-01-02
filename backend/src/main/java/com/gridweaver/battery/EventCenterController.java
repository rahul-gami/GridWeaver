package com.gridweaver.battery;

import com.gridweaver.device.DeviceRegistry;
import com.gridweaver.device.DeviceRecord;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/events")
public class EventCenterController {
    private final BatteryAuditService audit;
    private final DeviceRegistry registry;

    public EventCenterController(BatteryAuditService audit, DeviceRegistry registry) {
        this.audit = audit;
        this.registry = registry;
    }

    @GetMapping("/center")
    public EventCenterResponse center(
            @RequestParam(defaultValue = "100") int limit,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String eventType
    ) {
        String normalizedSeverity = normalize(severity);
        String normalizedZone = normalize(zoneId);
        String normalizedEvent = normalize(eventType);
        List<EventCenterEntry> entries = audit.recent(limit).stream()
                .map(this::toEntry)
                .filter(entry -> normalizedSeverity == null
                        || entry.severity().equalsIgnoreCase(normalizedSeverity))
                .filter(entry -> normalizedEvent == null
                        || entry.eventType().toLowerCase(Locale.ROOT).contains(normalizedEvent))
                .filter(entry -> normalizedZone == null
                        || entry.zoneId().equalsIgnoreCase(normalizedZone))
                .toList();
        return new EventCenterResponse(entries.size(), entries, Instant.now());
    }

    private EventCenterEntry toEntry(BatteryAuditEvent event) {
        DeviceRecord record = registry.findById(event.deviceId()).orElse(null);
        String zone = record == null ? "unknown" : record.device().zoneId();
        String severity = event.accepted() ? "INFO" : "WARNING";
        if (event.resultingState().name().equals("FAULT")) severity = "CRITICAL";
        return new EventCenterEntry(
                "battery-" + event.sequence(),
                event.timestamp(),
                severity,
                zone,
                event.deviceId(),
                event.event().name(),
                event.previousState().name(),
                event.resultingState().name(),
                event.accepted() ? "APPLIED" : "REJECTED",
                event.reason()
        );
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record EventCenterEntry(
            String id,
            Instant timestamp,
            String severity,
            String zoneId,
            String deviceId,
            String eventType,
            String previousState,
            String resultingState,
            String processingStatus,
            String reason
    ) {
    }

    public record EventCenterResponse(int count, List<EventCenterEntry> events, Instant generatedAt) {
    }
}
