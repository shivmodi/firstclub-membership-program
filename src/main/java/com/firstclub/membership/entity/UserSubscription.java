package com.firstclub.membership.entity;

import com.firstclub.membership.enums.Enums.SubscriptionStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_subscription")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSubscription {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    /**
     * Foreign key to the user service. We keep it as a plain UUID string
     * rather than a JPA relationship since users live in a separate domain.
     */
    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", nullable = false)
    private MembershipPlan plan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tier_id", nullable = false)
    private MembershipTier tier;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SubscriptionStatus status;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "auto_renew", nullable = false)
    private boolean autoRenew;

    /**
     * CONCURRENCY: Optimistic locking.
     * JPA increments this on every UPDATE. If two threads read the same version
     * and both try to write, the second write throws OptimisticLockException.
     * @see com.firstclub.membership.service.impl.SubscriptionServiceImpl — handled via @Retryable.
     */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    /**
     * CONCURRENCY: equals userId while ACTIVE, NULL otherwise.
     * Backs a UNIQUE index so the DB atomically rejects a second ACTIVE subscription
     * for the same user even if two subscribe requests race past the service-layer
     * check-then-insert. Kept in sync automatically — callers never set it.
     */
    @Column(name = "active_marker", length = 64)
    private String activeMarker;

    @PrePersist
    @PreUpdate
    private void syncActiveMarker() {
        this.activeMarker = (this.status == SubscriptionStatus.ACTIVE) ? this.userId : null;
    }

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // ---- Domain helpers ----

    public boolean isActive() {
        return SubscriptionStatus.ACTIVE.equals(this.status);
    }

    public boolean isExpired() {
        return LocalDate.now().isAfter(this.endDate);
    }
}
