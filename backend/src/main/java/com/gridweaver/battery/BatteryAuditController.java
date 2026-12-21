package com.gridweaver.battery;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/events")
public class BatteryAuditController {
    private final BatteryAuditService audit;
    public BatteryAuditController(BatteryAuditService audit) { this.audit = audit; }
    @GetMapping
    public List<BatteryAuditEvent> recent(@RequestParam(defaultValue = "100") int limit) {
        return audit.recent(limit);
    }
}
