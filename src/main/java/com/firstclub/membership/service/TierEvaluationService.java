package com.firstclub.membership.service;

/**
 * Evaluates which tier a user qualifies for and applies promotions.
 * Triggered asynchronously after an order is placed, and by a scheduled sweep.
 */
public interface TierEvaluationService {

    /**
     * Re-evaluates the user's tier against all configured criteria and,
     * if they qualify for a higher tier, promotes them.
     * Safe to call concurrently — guarded by optimistic locking.
     */
    void evaluateAndApply(String userId);
}
