package com.firstclub.membership.repository;

import com.firstclub.membership.entity.SubscriptionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SubscriptionHistoryRepository extends JpaRepository<SubscriptionHistory, String> {
    List<SubscriptionHistory> findBySubscriptionIdOrderByChangedAtDesc(String subscriptionId);

    /**
     * Full audit trail for a user across ALL their subscriptions (active, cancelled,
     * expired). The audit log is append-only and must remain retrievable after a
     * subscription is cancelled or the user re-subscribes — so we join through to
     * user_id rather than requiring a currently-active subscription.
     */
    @Query("SELECT h FROM SubscriptionHistory h WHERE h.subscription.userId = :userId ORDER BY h.changedAt DESC")
    List<SubscriptionHistory> findByUserIdOrderByChangedAtDesc(@Param("userId") String userId);
}
