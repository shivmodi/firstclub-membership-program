package com.firstclub.membership.service.impl;

import com.firstclub.membership.dto.response.ActiveBenefitsResponse;
import com.firstclub.membership.dto.response.BenefitResponse;
import com.firstclub.membership.entity.BenefitConfig;
import com.firstclub.membership.entity.UserSubscription;
import com.firstclub.membership.enums.Enums.BenefitType;
import com.firstclub.membership.enums.Enums.SubscriptionStatus;
import com.firstclub.membership.repository.BenefitConfigRepository;
import com.firstclub.membership.repository.UserSubscriptionRepository;
import com.firstclub.membership.service.BenefitResolverService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resolves the effective benefits for a user — called by the checkout flow.
 *
 * Returns a flattened structure so the checkout service can apply pricing
 * (discount %, free delivery) without understanding the tier/benefit model.
 *
 * If the user has no active membership, returns a "no benefits" response
 * rather than throwing — checkout should still work for non-members.
 */
@Service
@RequiredArgsConstructor
public class BenefitResolverServiceImpl implements BenefitResolverService {

    private final UserSubscriptionRepository subscriptionRepository;
    private final BenefitConfigRepository benefitRepository;

    @Override
    @Transactional(readOnly = true)
    public ActiveBenefitsResponse resolveActiveBenefits(String userId) {
        UserSubscription sub = subscriptionRepository
                .findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)
                .orElse(null);

        if (sub == null || sub.isExpired()) {
            return new ActiveBenefitsResponse(
                    userId, null, false, false, BigDecimal.ZERO,
                    false, false, false, List.of());
        }

        List<BenefitConfig> benefits = benefitRepository.findByTierIdAndActiveTrue(sub.getTier().getId());

        boolean freeDelivery = hasBenefit(benefits, BenefitType.FREE_DELIVERY);
        boolean earlyAccess = hasBenefit(benefits, BenefitType.EARLY_ACCESS);
        boolean exclusiveDeals = hasBenefit(benefits, BenefitType.EXCLUSIVE_DEALS);
        boolean prioritySupport = hasBenefit(benefits, BenefitType.PRIORITY_SUPPORT);
        BigDecimal discount = benefits.stream()
                .filter(b -> b.getBenefitType() == BenefitType.DISCOUNT_PERCENTAGE)
                .map(BenefitConfig::getValue)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        List<BenefitResponse> raw = benefits.stream()
                .map(b -> new BenefitResponse(b.getBenefitType().name(), b.getValue()))
                .toList();

        return new ActiveBenefitsResponse(
                userId, sub.getTier().getName(), true,
                freeDelivery, discount, earlyAccess, exclusiveDeals, prioritySupport, raw);
    }

    private boolean hasBenefit(List<BenefitConfig> benefits, BenefitType type) {
        return benefits.stream().anyMatch(b -> b.getBenefitType() == type);
    }
}
