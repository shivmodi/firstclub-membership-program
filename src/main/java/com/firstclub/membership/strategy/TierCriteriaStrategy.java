package com.firstclub.membership.strategy;

import com.firstclub.membership.entity.TierCriteriaConfig;
import com.firstclub.membership.enums.Enums.CriteriaType;

/**
 * Strategy interface for tier promotion criteria evaluation.
 *
 * EXTENSIBILITY CONTRACT:
 * To add a new promotion criterion (e.g. REFERRAL_COUNT):
 *   1. Add REFERRAL_COUNT to CriteriaType enum
 *   2. Implement this interface as a @Component
 *   3. Insert rows in tier_criteria_config
 *   4. ZERO changes to any existing class
 *
 * The TierEvaluationService uses a registry of all Strategy beans
 * and dispatches by supports() — no switch/if-else chains.
 */
public interface TierCriteriaStrategy {

    /** Returns true if this strategy handles the given criteria type. */
    boolean supports(CriteriaType criteriaType);

    /**
     * Evaluates whether the user meets the given criteria configuration.
     *
     * @param userId  the user being evaluated
     * @param config  the criteria config row (contains threshold, period, cohort key)
     * @return true if user meets the criterion
     */
    boolean evaluate(String userId, TierCriteriaConfig config);
}
