package com.firstclub.membership.service.impl;

import com.firstclub.membership.dto.response.BenefitResponse;
import com.firstclub.membership.dto.response.PlanResponse;
import com.firstclub.membership.dto.response.TierResponse;
import com.firstclub.membership.entity.BenefitConfig;
import com.firstclub.membership.entity.MembershipPlan;
import com.firstclub.membership.entity.MembershipTier;
import com.firstclub.membership.exception.ResourceNotFoundException;
import com.firstclub.membership.repository.BenefitConfigRepository;
import com.firstclub.membership.repository.MembershipPlanRepository;
import com.firstclub.membership.repository.MembershipTierRepository;
import com.firstclub.membership.service.MembershipCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read-side catalog service.
 *
 * @Cacheable: plans/tiers are read-heavy and change rarely, so they're cached.
 * Swap the default cache for Redis in production (config only — no code change).
 */
@Service
@RequiredArgsConstructor
public class MembershipCatalogServiceImpl implements MembershipCatalogService {

    private final MembershipPlanRepository planRepository;
    private final MembershipTierRepository tierRepository;
    private final BenefitConfigRepository benefitRepository;

    @Override
    @Cacheable("activePlans")
    @Transactional(readOnly = true)
    public List<PlanResponse> getAllActivePlans() {
        return planRepository.findByActiveTrue().stream()
                .map(this::toPlanResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PlanResponse getPlan(String planId) {
        MembershipPlan plan = planRepository.findByIdAndActiveTrue(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found: " + planId));
        return toPlanResponse(plan);
    }

    @Override
    @Cacheable("allTiers")
    @Transactional(readOnly = true)
    public List<TierResponse> getAllTiers() {
        return tierRepository.findAllByOrderByRankAsc().stream()
                .map(this::toTierResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TierResponse getTierWithBenefits(String tierId) {
        MembershipTier tier = tierRepository.findById(tierId)
                .orElseThrow(() -> new ResourceNotFoundException("Tier not found: " + tierId));
        return toTierResponse(tier);
    }

    // ---- Mappers ----

    private PlanResponse toPlanResponse(MembershipPlan plan) {
        return new PlanResponse(
                plan.getId(), plan.getName(), plan.getDurationType().name(),
                plan.getDurationDays(), plan.getPrice());
    }

    private TierResponse toTierResponse(MembershipTier tier) {
        List<BenefitResponse> benefits = benefitRepository.findByTierIdAndActiveTrue(tier.getId()).stream()
                .map(this::toBenefitResponse)
                .toList();
        return new TierResponse(tier.getId(), tier.getName(), tier.getRank(),
                tier.getDescription(), benefits);
    }

    private BenefitResponse toBenefitResponse(BenefitConfig b) {
        return new BenefitResponse(b.getBenefitType().name(), b.getValue());
    }
}
