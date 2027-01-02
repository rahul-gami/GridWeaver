package com.gridweaver.balancing;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/balancing")
public class BalancingController {
    private final BalancingService service;
    private final BalancingAuditService audit;

    public BalancingController(BalancingService service, BalancingAuditService audit) {
        this.service = service;
        this.audit = audit;
    }

    @GetMapping
    public RegionalBalancingSummary summary() {
        return service.balance();
    }

    @GetMapping("/decisions")
    public List<BalancingDecision> decisions(@RequestParam(defaultValue = "100") int limit) {
        return audit.recent(limit);
    }
}
