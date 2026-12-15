package com.gridweaver.device;

import com.gridweaver.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * Thread-safe in-memory registry storing GridWeaver's simulated devices and authoritative statuses.
 */
@Service
public class DeviceRegistry {

    private final ConcurrentHashMap<String, DeviceRecord> devices = new ConcurrentHashMap<>();

    public DeviceRecord register(Device device, DeviceStateSnapshot initialStatus) {
        DeviceRecord record = new DeviceRecord(device, initialStatus);
        DeviceRecord existing = devices.putIfAbsent(device.deviceId(), record);
        if (existing != null) {
            throw new IllegalArgumentException("Device already registered: " + device.deviceId());
        }
        return record;
    }

    public DeviceRecord registerIfAbsent(Device device, DeviceStateSnapshot initialStatus) {
        DeviceRecord candidate = new DeviceRecord(device, initialStatus);
        DeviceRecord existing = devices.putIfAbsent(device.deviceId(), candidate);
        return existing != null ? existing : candidate;
    }

    public Optional<DeviceRecord> findById(String deviceId) {
        if (deviceId == null || deviceId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(devices.get(deviceId.trim()));
    }

    public DeviceRecord getById(String deviceId) {
        return findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Device not found: " + deviceId));
    }

    public List<DeviceRecord> findAll(
            String zoneId,
            DeviceType deviceType,
            DeviceState state,
            String search
    ) {
        String normalizedZone = normalizeFilter(zoneId);
        String normalizedSearch = normalizeFilter(search);

        return devices.values().stream()
                .filter(record -> normalizedZone == null
                        || record.device().zoneId().toLowerCase(Locale.ROOT).equals(normalizedZone))
                .filter(record -> deviceType == null
                        || record.device().deviceType() == deviceType)
                .filter(record -> state == null
                        || record.status().currentState() == state)
                .filter(record -> normalizedSearch == null || matchesSearch(record, normalizedSearch))
                .sorted(Comparator.comparing(record -> record.device().deviceId()))
                .toList();
    }

    public DeviceRecord updateSnapshot(String deviceId, UnaryOperator<DeviceStateSnapshot> updater) {
        if (updater == null) {
            throw new IllegalArgumentException("updater must not be null");
        }
        String key = deviceId == null ? "" : deviceId.trim();
        DeviceRecord updated = devices.computeIfPresent(key, (id, current) -> {
            DeviceStateSnapshot nextStatus = updater.apply(current.status());
            return new DeviceRecord(current.device(), nextStatus);
        });
        if (updated == null) {
            throw new ResourceNotFoundException("Device not found: " + deviceId);
        }
        return updated;
    }

    public int count() {
        return devices.size();
    }

    public Map<DeviceState, Long> countByState() {
        Map<DeviceState, Long> counts = new EnumMap<>(DeviceState.class);
        for (DeviceState deviceState : DeviceState.values()) {
            counts.put(deviceState, 0L);
        }
        for (DeviceRecord record : devices.values()) {
            counts.merge(record.status().currentState(), 1L, Long::sum);
        }
        return counts;
    }

    public Map<String, Long> countByZone() {
        Map<String, Long> counts = new TreeMap<>();
        for (DeviceRecord record : devices.values()) {
            counts.merge(record.device().zoneId(), 1L, Long::sum);
        }
        return counts;
    }

    public void clear() {
        devices.clear();
    }

    private static String normalizeFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean matchesSearch(DeviceRecord record, String normalizedSearch) {
        return record.device().deviceId().toLowerCase(Locale.ROOT).contains(normalizedSearch)
                || record.device().zoneId().toLowerCase(Locale.ROOT).contains(normalizedSearch);
    }
}
