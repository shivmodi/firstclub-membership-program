package com.firstclub.membership.enums;

public final class Enums {

    private Enums() {}

    public enum DurationType {
        MONTHLY, QUARTERLY, YEARLY
    }

    public enum SubscriptionStatus {
        ACTIVE, CANCELLED, EXPIRED
    }

    public enum TierName {
        SILVER, GOLD, PLATINUM
    }

    /**
     * Criteria types supported for tier promotion.
     * Adding a new type requires:
     *   1. A new enum constant here
     *   2. A new TierCriteriaStrategy implementation (Spring auto-discovers it)
     *   3. A new row in tier_criteria_config
     * No existing code changes needed.
     */
    public enum CriteriaType {
        ORDER_COUNT,
        MONTHLY_SPEND,
        COHORT
    }

    /**
     * Benefit types surfaced to checkout and users.
     * Adding a new benefit requires:
     *   1. A new constant here
     *   2. A new row in benefit_config
     */
    public enum BenefitType {
        FREE_DELIVERY,
        DISCOUNT_PERCENTAGE,
        EARLY_ACCESS,
        EXCLUSIVE_DEALS,
        PRIORITY_SUPPORT
    }

    public enum ChangeType {
        SUBSCRIBED,
        UPGRADED,
        DOWNGRADED,
        CANCELLED,
        EXPIRED,
        RENEWED
    }
}
