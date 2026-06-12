package com.firstclub.membership.strategy.impl;

import com.firstclub.membership.entity.TierCriteriaConfig;
import com.firstclub.membership.enums.Enums.CriteriaType;
import com.firstclub.membership.service.OrderDataProvider;
import com.firstclub.membership.strategy.TierCriteriaStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Promotes a user if their total spend within the configured period
 * meets or exceeds the configured threshold.
 *
 * Example config: threshold_value=2000.00, period_days=30
 *   -> "spent 2000 or more in the last 30 days"
 */
@Component
@RequiredArgsConstructor
public class MonthlySpendStrategy implements TierCriteriaStrategy {

    private final OrderDataProvider orderDataProvider;

    @Override
    public boolean supports(CriteriaType criteriaType) {
        return CriteriaType.MONTHLY_SPEND == criteriaType;
    }

    @Override
    public boolean evaluate(String userId, TierCriteriaConfig config) {
        if (config.getThresholdValue() == null || config.getPeriodDays() == null) {
            return false;
        }
        BigDecimal totalSpend = orderDataProvider.getTotalSpend(userId, config.getPeriodDays());
        return totalSpend.compareTo(config.getThresholdValue()) >= 0;
    }
}
