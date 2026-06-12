package com.firstclub.membership.controller;

import com.firstclub.membership.dto.response.PlanResponse;
import com.firstclub.membership.dto.response.TierResponse;
import com.firstclub.membership.service.MembershipCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Public read APIs: browse plans and tiers before subscribing.
 */
@RestController
@RequestMapping("/api/v1/membership")
@RequiredArgsConstructor
public class MembershipCatalogController {

    private final MembershipCatalogService catalogService;

    @GetMapping("/plans")
    public ResponseEntity<List<PlanResponse>> getPlans() {
        return ResponseEntity.ok(catalogService.getAllActivePlans());
    }

    @GetMapping("/plans/{planId}")
    public ResponseEntity<PlanResponse> getPlan(@PathVariable String planId) {
        return ResponseEntity.ok(catalogService.getPlan(planId));
    }

    @GetMapping("/tiers")
    public ResponseEntity<List<TierResponse>> getTiers() {
        return ResponseEntity.ok(catalogService.getAllTiers());
    }

    @GetMapping("/tiers/{tierId}/benefits")
    public ResponseEntity<TierResponse> getTierBenefits(@PathVariable String tierId) {
        return ResponseEntity.ok(catalogService.getTierWithBenefits(tierId));
    }
}
