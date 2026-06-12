package com.firstclub.membership.controller;

import com.firstclub.membership.dto.request.ChangeTierRequest;
import com.firstclub.membership.dto.request.SubscribeRequest;
import com.firstclub.membership.dto.response.SubscriptionHistoryResponse;
import com.firstclub.membership.dto.response.SubscriptionResponse;
import com.firstclub.membership.service.SubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * User-facing subscription lifecycle APIs:
 * subscribe, view active, upgrade, downgrade, cancel, history.
 */
@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping
    public ResponseEntity<SubscriptionResponse> subscribe(@Valid @RequestBody SubscribeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(subscriptionService.subscribe(request));
    }

    @GetMapping("/{userId}/active")
    public ResponseEntity<SubscriptionResponse> getActive(@PathVariable String userId) {
        return ResponseEntity.ok(subscriptionService.getActiveSubscription(userId));
    }

    @PatchMapping("/{subscriptionId}/upgrade")
    public ResponseEntity<SubscriptionResponse> upgrade(@PathVariable String subscriptionId,
                                                        @Valid @RequestBody ChangeTierRequest request) {
        return ResponseEntity.ok(subscriptionService.upgradeTier(subscriptionId, request.targetTierId()));
    }

    @PatchMapping("/{subscriptionId}/downgrade")
    public ResponseEntity<SubscriptionResponse> downgrade(@PathVariable String subscriptionId,
                                                          @Valid @RequestBody ChangeTierRequest request) {
        return ResponseEntity.ok(subscriptionService.downgradeTier(subscriptionId, request.targetTierId()));
    }

    @DeleteMapping("/{subscriptionId}")
    public ResponseEntity<Void> cancel(@PathVariable String subscriptionId) {
        subscriptionService.cancel(subscriptionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{userId}/history")
    public ResponseEntity<List<SubscriptionHistoryResponse>> history(@PathVariable String userId) {
        return ResponseEntity.ok(subscriptionService.getHistory(userId));
    }
}
