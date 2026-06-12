package com.firstclub.membership;

import com.firstclub.membership.dto.request.SubscribeRequest;
import com.firstclub.membership.dto.response.SubscriptionHistoryResponse;
import com.firstclub.membership.dto.response.SubscriptionResponse;
import com.firstclub.membership.exception.BusinessRuleException;
import com.firstclub.membership.exception.ResourceNotFoundException;
import com.firstclub.membership.service.SubscriptionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Covers the full subscription lifecycle and every business-rule guard:
 * subscribe, duplicate guard, upgrade, downgrade, invalid up/down, cancel,
 * re-subscribe after cancel, and that the audit history survives cancellation.
 */
@SpringBootTest
class SubscriptionLifecycleTest {

    @Autowired SubscriptionService subscriptionService;

    private String newUser() {
        return "user-" + UUID.randomUUID();
    }

    @Test
    void subscribe_thenUpgrade_thenDowngrade_thenCancel() {
        String userId = newUser();

        SubscriptionResponse sub = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-monthly", "tier-silver"));
        assertEquals("SILVER", sub.tierName());
        assertEquals("ACTIVE", sub.status());

        // Upgrade Silver -> Platinum (skipping Gold is allowed; rank just has to be higher)
        SubscriptionResponse up = subscriptionService.upgradeTier(sub.subscriptionId(), "tier-platinum");
        assertEquals("PLATINUM", up.tierName());

        // Downgrade Platinum -> Gold
        SubscriptionResponse down = subscriptionService.downgradeTier(sub.subscriptionId(), "tier-gold");
        assertEquals("GOLD", down.tierName());

        // Cancel
        subscriptionService.cancel(sub.subscriptionId());

        // Active lookup now fails
        assertThrows(ResourceNotFoundException.class,
                () -> subscriptionService.getActiveSubscription(userId));
    }

    @Test
    void duplicateActiveSubscription_isRejected() {
        String userId = newUser();
        subscriptionService.subscribe(new SubscribeRequest(userId, "plan-monthly", "tier-silver"));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> subscriptionService.subscribe(
                        new SubscribeRequest(userId, "plan-yearly", "tier-gold")));
        assertTrue(ex.getMessage().contains("already has an active subscription"));
    }

    @Test
    void subscribe_withUnknownPlan_throwsNotFound() {
        assertThrows(ResourceNotFoundException.class,
                () -> subscriptionService.subscribe(
                        new SubscribeRequest(newUser(), "plan-NOPE", "tier-silver")));
    }

    @Test
    void subscribe_withUnknownTier_throwsNotFound() {
        assertThrows(ResourceNotFoundException.class,
                () -> subscriptionService.subscribe(
                        new SubscribeRequest(newUser(), "plan-monthly", "tier-NOPE")));
    }

    @Test
    void upgradeToSameOrLowerTier_isRejected() {
        String userId = newUser();
        SubscriptionResponse sub = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-monthly", "tier-gold"));

        // "Upgrade" to Silver is not an upgrade
        assertThrows(BusinessRuleException.class,
                () -> subscriptionService.upgradeTier(sub.subscriptionId(), "tier-silver"));
        // "Upgrade" to the same tier is not an upgrade
        assertThrows(BusinessRuleException.class,
                () -> subscriptionService.upgradeTier(sub.subscriptionId(), "tier-gold"));
    }

    @Test
    void downgradeToSameOrHigherTier_isRejected() {
        String userId = newUser();
        SubscriptionResponse sub = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-monthly", "tier-gold"));

        assertThrows(BusinessRuleException.class,
                () -> subscriptionService.downgradeTier(sub.subscriptionId(), "tier-platinum"));
        assertThrows(BusinessRuleException.class,
                () -> subscriptionService.downgradeTier(sub.subscriptionId(), "tier-gold"));
    }

    @Test
    void operationsOnUnknownSubscription_throwNotFound() {
        assertThrows(ResourceNotFoundException.class,
                () -> subscriptionService.upgradeTier("does-not-exist", "tier-gold"));
        assertThrows(ResourceNotFoundException.class,
                () -> subscriptionService.cancel("does-not-exist"));
    }

    @Test
    void canResubscribe_afterCancelling() {
        String userId = newUser();
        SubscriptionResponse first = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-monthly", "tier-silver"));
        subscriptionService.cancel(first.subscriptionId());

        // Cancelled -> the active guard no longer blocks a fresh subscription
        SubscriptionResponse second = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-yearly", "tier-gold"));
        assertEquals("ACTIVE", second.status());
        assertEquals("GOLD", second.tierName());
        assertNotEquals(first.subscriptionId(), second.subscriptionId());
    }

    @Test
    void auditHistory_survivesCancellation() {
        String userId = newUser();
        SubscriptionResponse sub = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-monthly", "tier-silver"));
        subscriptionService.upgradeTier(sub.subscriptionId(), "tier-gold");
        subscriptionService.cancel(sub.subscriptionId());

        // Even though there is no ACTIVE subscription, the append-only audit log
        // must still be retrievable (regression test for the history-after-cancel bug).
        List<SubscriptionHistoryResponse> history = subscriptionService.getHistory(userId);
        assertEquals(3, history.size());
        // Most recent first
        assertEquals("CANCELLED", history.get(0).changeType());
        assertEquals("UPGRADED", history.get(1).changeType());
        assertEquals("SUBSCRIBED", history.get(2).changeType());
    }

    @Test
    void subscriptionEndDate_matchesPlanDuration() {
        String userId = newUser();
        SubscriptionResponse monthly = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-monthly", "tier-silver"));
        // monthly plan = 30 days
        assertEquals(30, java.time.temporal.ChronoUnit.DAYS.between(
                monthly.startDate(), monthly.endDate()));
    }
}
