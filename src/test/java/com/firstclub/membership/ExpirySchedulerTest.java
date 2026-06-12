package com.firstclub.membership;

import com.firstclub.membership.entity.MembershipPlan;
import com.firstclub.membership.entity.MembershipTier;
import com.firstclub.membership.entity.UserSubscription;
import com.firstclub.membership.enums.Enums.SubscriptionStatus;
import com.firstclub.membership.repository.MembershipPlanRepository;
import com.firstclub.membership.repository.MembershipTierRepository;
import com.firstclub.membership.repository.UserSubscriptionRepository;
import com.firstclub.membership.scheduler.SubscriptionExpiryScheduler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Manually invokes the daily expiry cron job and verifies it correctly expires
 * only past-due ACTIVE subscriptions and leaves valid ones untouched.
 */
@SpringBootTest
class ExpirySchedulerTest {

    @Autowired SubscriptionExpiryScheduler scheduler;
    @Autowired UserSubscriptionRepository subscriptionRepository;
    @Autowired MembershipPlanRepository planRepository;
    @Autowired MembershipTierRepository tierRepository;

    private UserSubscription persistSub(LocalDate endDate, SubscriptionStatus status) {
        MembershipPlan plan = planRepository.findById("plan-monthly").orElseThrow();
        MembershipTier tier = tierRepository.findById("tier-silver").orElseThrow();
        UserSubscription sub = UserSubscription.builder()
                .id(UUID.randomUUID().toString())
                .userId("user-" + UUID.randomUUID())
                .plan(plan)
                .tier(tier)
                .status(status)
                .startDate(endDate.minusDays(30))
                .endDate(endDate)
                .autoRenew(true)
                .build();
        return subscriptionRepository.save(sub);
    }

    @Test
    void expiryJob_expiresPastDueActiveSubscriptions() {
        UserSubscription pastDue = persistSub(LocalDate.now().minusDays(1), SubscriptionStatus.ACTIVE);
        UserSubscription future  = persistSub(LocalDate.now().plusDays(10), SubscriptionStatus.ACTIVE);

        scheduler.expireSubscriptions();

        UserSubscription pastDueReloaded = subscriptionRepository.findById(pastDue.getId()).orElseThrow();
        UserSubscription futureReloaded  = subscriptionRepository.findById(future.getId()).orElseThrow();

        assertEquals(SubscriptionStatus.EXPIRED, pastDueReloaded.getStatus(), "past-due sub must be expired");
        assertEquals(SubscriptionStatus.ACTIVE, futureReloaded.getStatus(), "future sub must stay active");
    }

    @Test
    void expiryJob_ignoresAlreadyCancelledSubscriptions() {
        UserSubscription cancelled = persistSub(LocalDate.now().minusDays(5), SubscriptionStatus.CANCELLED);

        scheduler.expireSubscriptions();

        UserSubscription reloaded = subscriptionRepository.findById(cancelled.getId()).orElseThrow();
        // It was past-due but already CANCELLED — the job only touches ACTIVE rows
        assertEquals(SubscriptionStatus.CANCELLED, reloaded.getStatus());
    }
}
