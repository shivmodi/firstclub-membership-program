package com.firstclub.membership.service;

import com.firstclub.membership.dto.response.ActiveBenefitsResponse;

/**
 * Resolves the effective benefits for a user at a point in time.
 * Called by the checkout/cart flow to enrich pricing (discount %, free delivery).
 */
public interface BenefitResolverService {
    ActiveBenefitsResponse resolveActiveBenefits(String userId);
}
