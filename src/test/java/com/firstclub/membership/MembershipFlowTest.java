package com.firstclub.membership;

import com.firstclub.membership.dto.request.SubscribeRequest;
import com.firstclub.membership.dto.response.ActiveBenefitsResponse;
import com.firstclub.membership.dto.response.SubscriptionResponse;
import com.firstclub.membership.service.BenefitResolverService;
import com.firstclub.membership.service.SubscriptionService;
import com.firstclub.membership.service.TierEvaluationService;
import com.firstclub.membership.service.impl.StubOrderDataProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end flow test:
 *   subscribe (Silver) -> seed order stats -> evaluate -> auto-promoted to Gold
 *   -> resolve benefits reflects Gold.
 */
@SpringBootTest
class MembershipFlowTest {

    @Autowired SubscriptionService subscriptionService;
    @Autowired TierEvaluationService tierEvaluationService;
    @Autowired BenefitResolverService benefitResolverService;
    @Autowired StubOrderDataProvider orderDataProvider;

    @Test
    void fullLifecycle_subscribeThenAutoPromoteToGold() {
        String userId = "user-" + UUID.randomUUID();

        // 1. Subscribe to a monthly plan at Silver tier
        SubscriptionResponse sub = subscriptionService.subscribe(
                new SubscribeRequest(userId, "plan-monthly", "tier-silver"));
        assertEquals("SILVER", sub.tierName());
        assertEquals("ACTIVE", sub.status());

        // 2. Seed order stats that qualify for Gold (>=5 orders in 30 days)
        orderDataProvider.setOrderStats(userId, 6, BigDecimal.valueOf(1000));

        // 3. Evaluate -> should promote to Gold
        tierEvaluationService.evaluateAndApply(userId);

        SubscriptionResponse afterEval = subscriptionService.getActiveSubscription(userId);
        assertEquals("GOLD", afterEval.tierName());

        // 4. Benefits should now reflect Gold (10% discount)
        ActiveBenefitsResponse benefits = benefitResolverService.resolveActiveBenefits(userId);
        assertTrue(benefits.hasMembership());
        assertTrue(benefits.freeDelivery());
        assertEquals(0, BigDecimal.valueOf(10.0).compareTo(benefits.discountPercentage()));
    }

    @Test
    void cohortUser_promotedToPlatinum() {
        String userId = "user-" + UUID.randomUUID();
        subscriptionService.subscribe(new SubscribeRequest(userId, "plan-yearly", "tier-silver"));

        orderDataProvider.addToCohort(userId, "CORPORATE_EMPLOYEE");
        tierEvaluationService.evaluateAndApply(userId);

        SubscriptionResponse afterEval = subscriptionService.getActiveSubscription(userId);
        assertEquals("PLATINUM", afterEval.tierName());
    }
}
