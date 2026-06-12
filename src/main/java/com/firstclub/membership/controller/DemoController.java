package com.firstclub.membership.controller;

import com.firstclub.membership.service.TierEvaluationService;
import com.firstclub.membership.service.impl.StubOrderDataProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * DEMO-ONLY helper endpoints to seed order stats / cohorts so tier promotion
 * can be exercised end-to-end without a real Order service.
 * Remove in production.
 */
@RestController
@RequestMapping("/api/v1/demo")
@RequiredArgsConstructor
public class DemoController {

    private final StubOrderDataProvider orderDataProvider;
    private final TierEvaluationService tierEvaluationService;

    /** Seed a user's order count and total spend. */
    @PostMapping("/users/{userId}/order-stats")
    public ResponseEntity<String> seedOrderStats(@PathVariable String userId,
                                                 @RequestParam long orderCount,
                                                 @RequestParam BigDecimal totalSpend) {
        orderDataProvider.setOrderStats(userId, orderCount, totalSpend);
        return ResponseEntity.ok("Seeded order stats for " + userId);
    }

    /** Add a user to a cohort (e.g. CORPORATE_EMPLOYEE). */
    @PostMapping("/users/{userId}/cohort")
    public ResponseEntity<String> addCohort(@PathVariable String userId,
                                            @RequestBody Map<String, String> body) {
        String cohortKey = body.get("cohortKey");
        orderDataProvider.addToCohort(userId, cohortKey);
        return ResponseEntity.ok("Added " + userId + " to cohort " + cohortKey);
    }

    /** Synchronously trigger evaluation (handy for demos/tests). */
    @PostMapping("/users/{userId}/evaluate-now")
    public ResponseEntity<String> evaluateNow(@PathVariable String userId) {
        tierEvaluationService.evaluateAndApply(userId);
        return ResponseEntity.ok("Evaluated tier for " + userId);
    }
}
