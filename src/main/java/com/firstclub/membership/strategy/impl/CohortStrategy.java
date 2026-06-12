package com.firstclub.membership.strategy.impl;

import com.firstclub.membership.entity.TierCriteriaConfig;
import com.firstclub.membership.enums.Enums.CriteriaType;
import com.firstclub.membership.service.OrderDataProvider;
import com.firstclub.membership.strategy.TierCriteriaStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Promotes a user if they belong to the configured cohort.
 *
 * Example config: cohort_key="CORPORATE_EMPLOYEE"
 *   -> "user belongs to the corporate-employee cohort"
 */
@Component
@RequiredArgsConstructor
public class CohortStrategy implements TierCriteriaStrategy {

    private final OrderDataProvider orderDataProvider;

    @Override
    public boolean supports(CriteriaType criteriaType) {
        return CriteriaType.COHORT == criteriaType;
    }

    @Override
    public boolean evaluate(String userId, TierCriteriaConfig config) {
        if (!StringUtils.hasText(config.getCohortKey())) {
            return false;
        }
        return orderDataProvider.isUserInCohort(userId, config.getCohortKey());
    }
}
