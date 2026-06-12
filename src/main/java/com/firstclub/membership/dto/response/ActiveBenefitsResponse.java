package com.firstclub.membership.dto.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * Flattened, checkout-friendly view of a user's active benefits.
 * The boolean flags + discount let the checkout service apply pricing directly
 * without understanding the tier model.
 */
public record ActiveBenefitsResponse(
        String userId, String tierName, boolean hasMembership,
        boolean freeDelivery, BigDecimal discountPercentage, boolean earlyAccess,
        boolean exclusiveDeals, boolean prioritySupport, List<BenefitResponse> rawBenefits
) {}
