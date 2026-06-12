package com.firstclub.membership.controller;

import com.firstclub.membership.dto.response.ActiveBenefitsResponse;
import com.firstclub.membership.event.OrderPlacedEvent;
import com.firstclub.membership.service.BenefitResolverService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Integration APIs called by the shopping/checkout journey.
 *
 *  - GET benefits/active : checkout calls this to apply membership pricing
 *  - POST tier/evaluate  : order service calls this after an order is placed,
 *                          which publishes an event for async tier re-evaluation
 */
@RestController
@RequestMapping("/api/v1/membership")
@RequiredArgsConstructor
public class CheckoutIntegrationController {

    private final BenefitResolverService benefitResolverService;
    private final ApplicationEventPublisher eventPublisher;

    @GetMapping("/{userId}/benefits/active")
    public ResponseEntity<ActiveBenefitsResponse> activeBenefits(@PathVariable String userId) {
        return ResponseEntity.ok(benefitResolverService.resolveActiveBenefits(userId));
    }

    @PostMapping("/{userId}/tier/evaluate")
    public ResponseEntity<String> evaluateTier(@PathVariable String userId) {
        // Fire-and-forget: publish event, return immediately. Evaluation runs async.
        eventPublisher.publishEvent(new OrderPlacedEvent(userId));
        return ResponseEntity.accepted().body("Tier evaluation queued for user: " + userId);
    }
}
