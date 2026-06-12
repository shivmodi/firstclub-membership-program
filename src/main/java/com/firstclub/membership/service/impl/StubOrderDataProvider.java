package com.firstclub.membership.service.impl;

import com.firstclub.membership.service.OrderDataProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * DEMO stub for the external Order domain.
 *
 * In production this would call the Order microservice. For a runnable,
 * demo-able assignment we keep an in-memory store that can be seeded via the
 * test/demo endpoints, so tier promotions can be exercised end-to-end.
 *
 * Thread-safe (ConcurrentHashMap) so concurrent evaluations are well-defined.
 */
@Service
@Slf4j
public class StubOrderDataProvider implements OrderDataProvider {

    private final Map<String, Long> orderCounts = new ConcurrentHashMap<>();
    private final Map<String, BigDecimal> totalSpends = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> userCohorts = new ConcurrentHashMap<>();

    @Override
    public long getOrderCount(String userId, int periodDays) {
        return orderCounts.getOrDefault(userId, 0L);
    }

    @Override
    public BigDecimal getTotalSpend(String userId, int periodDays) {
        return totalSpends.getOrDefault(userId, BigDecimal.ZERO);
    }

    @Override
    public boolean isUserInCohort(String userId, String cohortKey) {
        return userCohorts.getOrDefault(userId, Set.of()).contains(cohortKey);
    }

    // ---- Demo seeding helpers (called by DemoController) ----

    public void setOrderStats(String userId, long orderCount, BigDecimal totalSpend) {
        orderCounts.put(userId, orderCount);
        totalSpends.put(userId, totalSpend);
        log.info("Seeded order stats for {}: count={}, spend={}", userId, orderCount, totalSpend);
    }

    public void addToCohort(String userId, String cohortKey) {
        userCohorts.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(cohortKey);
        log.info("Added {} to cohort {}", userId, cohortKey);
    }
}
