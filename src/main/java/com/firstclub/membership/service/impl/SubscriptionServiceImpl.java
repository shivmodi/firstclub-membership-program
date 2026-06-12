package com.firstclub.membership.service.impl;

import com.firstclub.membership.dto.request.SubscribeRequest;
import com.firstclub.membership.dto.response.SubscriptionHistoryResponse;
import com.firstclub.membership.dto.response.SubscriptionResponse;
import com.firstclub.membership.entity.MembershipPlan;
import com.firstclub.membership.entity.MembershipTier;
import com.firstclub.membership.entity.SubscriptionHistory;
import com.firstclub.membership.entity.UserSubscription;
import com.firstclub.membership.enums.Enums.ChangeType;
import com.firstclub.membership.enums.Enums.SubscriptionStatus;
import com.firstclub.membership.exception.BusinessRuleException;
import com.firstclub.membership.exception.ResourceNotFoundException;
import com.firstclub.membership.repository.*;
import com.firstclub.membership.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Core subscription lifecycle service.
 *
 * CONCURRENCY MODEL:
 * - UserSubscription carries a @Version field (optimistic lock).
 * - Mutating methods are annotated @Retryable on OptimisticLockingFailureException:
 *   if two requests race on the same subscription, the loser retries with fresh
 *   state rather than corrupting data or holding a pessimistic DB lock.
 * - Each retry runs in its own transaction (method-level @Transactional).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionServiceImpl implements SubscriptionService {

    private final UserSubscriptionRepository subscriptionRepository;
    private final MembershipPlanRepository planRepository;
    private final MembershipTierRepository tierRepository;
    private final SubscriptionHistoryRepository historyRepository;

    @Override
    @Transactional
    public SubscriptionResponse subscribe(SubscribeRequest request) {
        // Guard: one active subscription per user.
        if (subscriptionRepository.existsByUserIdAndStatus(request.userId(), SubscriptionStatus.ACTIVE)) {
            throw new BusinessRuleException(
                    "User already has an active subscription: " + request.userId());
        }

        MembershipPlan plan = planRepository.findByIdAndActiveTrue(request.planId())
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found: " + request.planId()));
        MembershipTier tier = tierRepository.findById(request.tierId())
                .orElseThrow(() -> new ResourceNotFoundException("Tier not found: " + request.tierId()));

        LocalDate start = LocalDate.now();
        LocalDate end = start.plusDays(plan.getDurationDays());

        UserSubscription sub = UserSubscription.builder()
                .id(UUID.randomUUID().toString())
                .userId(request.userId())
                .plan(plan)
                .tier(tier)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(start)
                .endDate(end)
                .autoRenew(true)
                .build();

        sub = subscriptionRepository.save(sub);
        recordHistory(sub, ChangeType.SUBSCRIBED, null, tier, "USER", "Initial subscription");
        log.info("User {} subscribed to plan {} tier {}", request.userId(), plan.getName(), tier.getName());
        return toResponse(sub);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionResponse getActiveSubscription(String userId) {
        UserSubscription sub = subscriptionRepository
                .findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No active subscription for user: " + userId));
        return toResponse(sub);
    }

    @Override
    @Retryable(retryFor = OptimisticLockingFailureException.class,
            maxAttempts = 3, backoff = @Backoff(delay = 50))
    @Transactional
    public SubscriptionResponse upgradeTier(String subscriptionId, String targetTierId) {
        UserSubscription sub = loadActive(subscriptionId);
        MembershipTier target = loadTier(targetTierId);
        MembershipTier current = sub.getTier();

        if (target.getRank() <= current.getRank()) {
            throw new BusinessRuleException(String.format(
                    "Target tier %s is not an upgrade over current tier %s",
                    target.getName(), current.getName()));
        }

        sub.setTier(target);
        sub = subscriptionRepository.save(sub);  // may throw OptimisticLockingFailureException -> retried
        recordHistory(sub, ChangeType.UPGRADED, current, target, "USER", "Tier upgrade");
        log.info("Subscription {} upgraded {} -> {}", subscriptionId, current.getName(), target.getName());
        return toResponse(sub);
    }

    @Override
    @Retryable(retryFor = OptimisticLockingFailureException.class,
            maxAttempts = 3, backoff = @Backoff(delay = 50))
    @Transactional
    public SubscriptionResponse downgradeTier(String subscriptionId, String targetTierId) {
        UserSubscription sub = loadActive(subscriptionId);
        MembershipTier target = loadTier(targetTierId);
        MembershipTier current = sub.getTier();

        if (target.getRank() >= current.getRank()) {
            throw new BusinessRuleException(String.format(
                    "Target tier %s is not a downgrade from current tier %s",
                    target.getName(), current.getName()));
        }

        sub.setTier(target);
        sub = subscriptionRepository.save(sub);
        recordHistory(sub, ChangeType.DOWNGRADED, current, target, "USER", "Tier downgrade");
        log.info("Subscription {} downgraded {} -> {}", subscriptionId, current.getName(), target.getName());
        return toResponse(sub);
    }

    @Override
    @Retryable(retryFor = OptimisticLockingFailureException.class,
            maxAttempts = 3, backoff = @Backoff(delay = 50))
    @Transactional
    public void cancel(String subscriptionId) {
        UserSubscription sub = loadActive(subscriptionId);
        sub.setStatus(SubscriptionStatus.CANCELLED);
        sub.setAutoRenew(false);
        subscriptionRepository.save(sub);
        recordHistory(sub, ChangeType.CANCELLED, sub.getTier(), sub.getTier(), "USER", "Subscription cancelled");
        log.info("Subscription {} cancelled", subscriptionId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionHistoryResponse> getHistory(String userId) {
        // Audit log is append-only and survives cancellation / re-subscription —
        // query by userId across all subscriptions, not just the active one.
        return historyRepository.findByUserIdOrderByChangedAtDesc(userId).stream()
                .map(this::toHistoryResponse)
                .toList();
    }

    // ---- Helpers ----

    private UserSubscription loadActive(String subscriptionId) {
        UserSubscription sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Subscription not found: " + subscriptionId));
        if (!sub.isActive()) {
            throw new BusinessRuleException("Subscription is not active: " + subscriptionId);
        }
        return sub;
    }

    private MembershipTier loadTier(String tierId) {
        return tierRepository.findById(tierId)
                .orElseThrow(() -> new ResourceNotFoundException("Tier not found: " + tierId));
    }

    private void recordHistory(UserSubscription sub, ChangeType type,
                               MembershipTier from, MembershipTier to,
                               String changedBy, String notes) {
        SubscriptionHistory history = SubscriptionHistory.builder()
                .id(UUID.randomUUID().toString())
                .subscription(sub)
                .changeType(type)
                .fromTier(from)
                .toTier(to)
                .fromPlan(sub.getPlan())
                .toPlan(sub.getPlan())
                .changedBy(changedBy)
                .notes(notes)
                .build();
        historyRepository.save(history);
    }

    private SubscriptionResponse toResponse(UserSubscription sub) {
        return new SubscriptionResponse(
                sub.getId(), sub.getUserId(), sub.getPlan().getName(), sub.getTier().getName(),
                sub.getStatus().name(), sub.getStartDate(), sub.getEndDate(), sub.isAutoRenew());
    }

    private SubscriptionHistoryResponse toHistoryResponse(SubscriptionHistory h) {
        return new SubscriptionHistoryResponse(
                h.getChangeType().name(),
                h.getFromTier() != null ? h.getFromTier().getName() : null,
                h.getToTier() != null ? h.getToTier().getName() : null,
                h.getChangedBy(), h.getChangedAt(), h.getNotes());
    }
}
