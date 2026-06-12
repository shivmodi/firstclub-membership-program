package com.firstclub.membership.service.impl;

import com.firstclub.membership.entity.MembershipTier;
import com.firstclub.membership.entity.TierCriteriaConfig;
import com.firstclub.membership.entity.UserSubscription;
import com.firstclub.membership.enums.Enums.ChangeType;
import com.firstclub.membership.enums.Enums.SubscriptionStatus;
import com.firstclub.membership.entity.SubscriptionHistory;
import com.firstclub.membership.repository.*;
import com.firstclub.membership.service.TierEvaluationService;
import com.firstclub.membership.strategy.TierCriteriaStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Evaluates a user's eligible tier and promotes them if they qualify for a higher one.
 *
 * EXTENSIBILITY:
 * - Injects ALL TierCriteriaStrategy beans (constructor list injection).
 * - Dispatches each criteria config to the strategy that supports() it.
 * - No switch/if-else on criteria type — adding a strategy needs zero changes here.
 *
 * CRITERIA SEMANTICS:
 * - A tier may have multiple criteria rows (e.g. ORDER_COUNT OR MONTHLY_SPEND OR COHORT).
 * - A user qualifies for a tier if ANY of its active criteria evaluate true (OR semantics).
 * - We pick the HIGHEST-rank tier the user qualifies for.
 *
 * CONCURRENCY:
 * - @Retryable guards the promotion write against optimistic lock conflicts
 *   (e.g. a concurrent user-initiated upgrade).
 * - We only ever promote (never auto-downgrade) to avoid fighting manual changes.
 */
@Service
@Slf4j
public class TierEvaluationServiceImpl implements TierEvaluationService {

    private final List<TierCriteriaStrategy> strategies;
    private final UserSubscriptionRepository subscriptionRepository;
    private final MembershipTierRepository tierRepository;
    private final TierCriteriaConfigRepository criteriaRepository;
    private final SubscriptionHistoryRepository historyRepository;

    public TierEvaluationServiceImpl(List<TierCriteriaStrategy> strategies,
                                     UserSubscriptionRepository subscriptionRepository,
                                     MembershipTierRepository tierRepository,
                                     TierCriteriaConfigRepository criteriaRepository,
                                     SubscriptionHistoryRepository historyRepository) {
        this.strategies = strategies;
        this.subscriptionRepository = subscriptionRepository;
        this.tierRepository = tierRepository;
        this.criteriaRepository = criteriaRepository;
        this.historyRepository = historyRepository;
        log.info("TierEvaluationService initialized with {} strategies: {}",
                strategies.size(),
                strategies.stream().map(s -> s.getClass().getSimpleName()).toList());
    }

    @Override
    @Retryable(retryFor = OptimisticLockingFailureException.class,
            maxAttempts = 3, backoff = @Backoff(delay = 50))
    @Transactional
    public void evaluateAndApply(String userId) {
        UserSubscription sub = subscriptionRepository
                .findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)
                .orElse(null);
        if (sub == null) {
            log.debug("No active subscription to evaluate for user {}", userId);
            return;
        }

        MembershipTier eligibleTier = computeHighestEligibleTier(userId);
        if (eligibleTier == null) {
            return;
        }

        // Only promote — never override a manual change downward.
        if (eligibleTier.getRank() > sub.getTier().getRank()) {
            MembershipTier previous = sub.getTier();
            sub.setTier(eligibleTier);
            sub = subscriptionRepository.save(sub);
            recordPromotion(sub, previous, eligibleTier);
            log.info("User {} auto-promoted {} -> {}",
                    userId, previous.getName(), eligibleTier.getName());
        }
    }

    /**
     * Returns the highest-rank tier whose criteria the user satisfies, or null.
     */
    private MembershipTier computeHighestEligibleTier(String userId) {
        List<MembershipTier> tiersHighToLow = tierRepository.findAllByOrderByRankAsc().stream()
                .sorted(Comparator.comparingInt(MembershipTier::getRank).reversed())
                .toList();

        for (MembershipTier tier : tiersHighToLow) {
            List<TierCriteriaConfig> configs = criteriaRepository.findByTierIdAndActiveTrue(tier.getId());
            if (!configs.isEmpty() && qualifiesForAny(userId, configs)) {
                return tier;
            }
        }
        return null;
    }

    /** OR semantics: user qualifies if ANY criterion passes. */
    private boolean qualifiesForAny(String userId, List<TierCriteriaConfig> configs) {
        for (TierCriteriaConfig config : configs) {
            TierCriteriaStrategy strategy = resolveStrategy(config);
            if (strategy != null && strategy.evaluate(userId, config)) {
                return true;
            }
        }
        return false;
    }

    /** Registry dispatch — find the strategy that supports this criteria type. */
    private TierCriteriaStrategy resolveStrategy(TierCriteriaConfig config) {
        return strategies.stream()
                .filter(s -> s.supports(config.getCriteriaType()))
                .findFirst()
                .orElse(null);
    }

    private void recordPromotion(UserSubscription sub, MembershipTier from, MembershipTier to) {
        SubscriptionHistory history = SubscriptionHistory.builder()
                .id(UUID.randomUUID().toString())
                .subscription(sub)
                .changeType(ChangeType.UPGRADED)
                .fromTier(from)
                .toTier(to)
                .fromPlan(sub.getPlan())
                .toPlan(sub.getPlan())
                .changedBy("SYSTEM")
                .notes("Automatic tier promotion based on criteria")
                .build();
        historyRepository.save(history);
    }
}
