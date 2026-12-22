package com.gridweaver.battery;

import com.gridweaver.device.DeviceStateSnapshot;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/** Bounded process-local audit journal; persistence is intentionally deferred to the Kafka/storage phases. */
@Service
public class BatteryAuditService {
    private static final int CAPACITY = 2_000;
    private final AtomicLong sequence = new AtomicLong();
    private final ConcurrentLinkedDeque<BatteryAuditEvent> events = new ConcurrentLinkedDeque<>();

    public void record(String deviceId, BatteryEvent event, DeviceStateSnapshot before,
                       DeviceStateSnapshot after, boolean accepted, String reason, Instant timestamp) {
        events.addFirst(new BatteryAuditEvent(sequence.incrementAndGet(), timestamp, deviceId, event,
                before.currentState(), after.currentState(), accepted, after.stateVersion(), reason));
        while (events.size() > CAPACITY) events.pollLast();
    }

    public List<BatteryAuditEvent> recent(int requestedLimit) {
        int limit = Math.max(1, Math.min(requestedLimit, 500));
        List<BatteryAuditEvent> result = new ArrayList<>(limit);
        for (BatteryAuditEvent event : events) {
            if (result.size() == limit) break;
            result.add(event);
        }
        result.sort(Comparator.comparingLong(BatteryAuditEvent::sequence).reversed());
        return List.copyOf(result);
    }

    public int size() {
        return events.size();
    }
}
