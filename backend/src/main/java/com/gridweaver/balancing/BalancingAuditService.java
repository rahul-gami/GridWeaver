package com.gridweaver.balancing;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

@Service
public class BalancingAuditService {
    private static final int CAPACITY = 1_000;
    private final ConcurrentLinkedDeque<BalancingDecision> decisions = new ConcurrentLinkedDeque<>();

    public void record(BalancingDecision decision) {
        decisions.addFirst(decision);
        while (decisions.size() > CAPACITY) decisions.pollLast();
    }

    public List<BalancingDecision> recent(int limit) {
        int bounded = Math.max(1, Math.min(limit, 500));
        List<BalancingDecision> result = new ArrayList<>(bounded);
        decisions.forEach(decision -> {
            if (result.size() < bounded) result.add(decision);
        });
        return List.copyOf(result);
    }
}
