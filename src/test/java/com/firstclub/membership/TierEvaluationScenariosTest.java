package com.firstclub.membership;

import com.firstclub.membership.dto.request.SubscribeRequest;
import com.firstclub.membership.dto.response.SubscriptionResponse;
import com.firstclub.membership.service.SubscriptionService;
import com.firstclub.membership.service.TierEvaluationService;
import com.firstclub.membership.service.impl.StubOrderDataProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Exercises every tier-promotion path the Strategy layer supports:
 * order-count, monthly-spend, cohort, no-qualification, highest-wins, and the
 * "only promote, never auto-demote" rule.
 */
@SpringBootTest
class TierEvaluationScenariosTest {

    @Autowired SubscriptionService subscriptionService;
    @Autowired TierEvaluationService tierEvaluationService;
    @Autowired StubOrderDataProvider orderDataProvider;

    private String subscribeSilver() {
        String userId = "user-" + UUID.randomUUID();
        subscriptionService.subscribe(new SubscribeRequest(userId, "plan-monthly", "tier-silver"));
        return userId;
    }

    private String currentTier(String userId) {
        return subscriptionService.getActiveSubscription(userId).tierName();
    }

    @Test
    void orderCount_promotesToGold() {
        String userId = subscribeSilver();
        orderDataProvider.setOrderStats(userId, 6, BigDecimal.ZERO); // Gold needs >= 5 orders
        tierEvaluationService.evaluateAndApply(userId);
        assertEquals("GOLD", currentTier(userId));
    }

    @Test
    void monthlySpend_promotesToGold() {
        String userId = subscribeSilver();
        orderDataProvider.setOrderStats(userId, 0, BigDecimal.valueOf(2500)); // Gold needs >= 2000 spend
        tierEvaluationService.evaluateAndApply(userId);
        assertEquals("GOLD", currentTier(userId));
    }

    @Test
    void highOrderCount_promotesStraightToPlatinum() {
        String userId = subscribeSilver();
        orderDataProvider.setOrderStats(userId, 12, BigDecimal.ZERO); // Platinum needs >= 10 orders
        tierEvaluationService.evaluateAndApply(userId);
        assertEquals("PLATINUM", currentTier(userId)); // highest qualifying tier wins
    }

    @Test
    void cohortMembership_promotesToPlatinum() {
        String userId = subscribeSilver();
        orderDataProvider.addToCohort(userId, "CORPORATE_EMPLOYEE");
        tierEvaluationService.evaluateAndApply(userId);
        assertEquals("PLATINUM", currentTier(userId));
    }

    @Test
    void belowAllThresholds_staysSilver() {
        String userId = subscribeSilver();
        orderDataProvider.setOrderStats(userId, 1, BigDecimal.valueOf(50));
        tierEvaluationService.evaluateAndApply(userId);
        assertEquals("SILVER", currentTier(userId));
    }

    @Test
    void evaluation_neverDowngrades() {
        String userId = "user-" + UUID.randomUUID();
        // Start the user manually at Platinum
        SubscriptionResponse sub = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-monthly", "tier-platinum"));
        assertEquals("PLATINUM", sub.tierName());

        // Even with zero activity, evaluation must NOT pull them down
        orderDataProvider.setOrderStats(userId, 0, BigDecimal.ZERO);
        tierEvaluationService.evaluateAndApply(userId);
        assertEquals("PLATINUM", currentTier(userId));
    }

    @Test
    void evaluation_isProgressive_silverThenGoldThenPlatinum() {
        String userId = subscribeSilver();

        orderDataProvider.setOrderStats(userId, 6, BigDecimal.ZERO);
        tierEvaluationService.evaluateAndApply(userId);
        assertEquals("GOLD", currentTier(userId));

        orderDataProvider.setOrderStats(userId, 11, BigDecimal.ZERO);
        tierEvaluationService.evaluateAndApply(userId);
        assertEquals("PLATINUM", currentTier(userId));
    }

    @Test
    void evaluation_withNoActiveSubscription_isNoOp() {
        String userId = "user-" + UUID.randomUUID();
        orderDataProvider.setOrderStats(userId, 99, BigDecimal.valueOf(99999));
        // No subscription exists — must not throw, must not create anything
        tierEvaluationService.evaluateAndApply(userId);
    }
}
