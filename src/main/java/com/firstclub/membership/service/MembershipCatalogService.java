package com.firstclub.membership.service;

import com.firstclub.membership.dto.response.PlanResponse;
import com.firstclub.membership.dto.response.TierResponse;

import java.util.List;

/**
 * Read-side service for the membership catalog: plans and tiers with benefits.
 * These are read-heavy, rarely-changing — prime cache candidates.
 */
public interface MembershipCatalogService {
    List<PlanResponse> getAllActivePlans();
    PlanResponse getPlan(String planId);
    List<TierResponse> getAllTiers();
    TierResponse getTierWithBenefits(String tierId);
}
