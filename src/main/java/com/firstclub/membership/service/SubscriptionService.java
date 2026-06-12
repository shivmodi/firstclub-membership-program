package com.firstclub.membership.service;

import com.firstclub.membership.dto.request.SubscribeRequest;
import com.firstclub.membership.dto.response.SubscriptionResponse;
import com.firstclub.membership.dto.response.SubscriptionHistoryResponse;

import java.util.List;

/**
 * Lifecycle service for user subscriptions: subscribe, upgrade, downgrade, cancel, track.
 * All mutating operations are concurrency-safe via optimistic locking + retry.
 */
public interface SubscriptionService {
    SubscriptionResponse subscribe(SubscribeRequest request);
    SubscriptionResponse getActiveSubscription(String userId);
    SubscriptionResponse upgradeTier(String subscriptionId, String targetTierId);
    SubscriptionResponse downgradeTier(String subscriptionId, String targetTierId);
    void cancel(String subscriptionId);
    List<SubscriptionHistoryResponse> getHistory(String userId);
}
