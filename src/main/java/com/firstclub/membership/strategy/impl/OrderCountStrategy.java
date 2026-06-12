package com.firstclub.membership.strategy.impl;

import com.firstclub.membership.entity.TierCriteriaConfig;
import com.firstclub.membership.enums.Enums.CriteriaType;
import com.firstclub.membership.service.OrderDataProvider;
import com.firstclub.membership.strategy.TierCriteriaStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Promotes a user if their order count within the configured period
 * meets or exceeds the configured threshold.
 *
 * Example config: threshold_value=5, period_days=30
 *   -> "5 or more orders in the last 30 days"
 */
@Component
@RequiredArgsConstructor
public class OrderCountStrategy implements TierCriteriaStrategy {

    private final OrderDataProvider orderDataProvider;

    @Override
    public boolean supports(CriteriaType criteriaType) {
        return CriteriaType.ORDER_COUNT == criteriaType;
    }

    @Override
    public boolean evaluate(String userId, TierCriteriaConfig config) {
        if (config.getThresholdValue() == null || config.getPeriodDays() == null) {
            return false;
        }
        long orderCount = orderDataProvider.getOrderCount(userId, config.getPeriodDays());
        return orderCount >= config.getThresholdValue().longValue();
    }
}
