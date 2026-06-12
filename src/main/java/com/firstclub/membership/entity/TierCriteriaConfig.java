package com.firstclub.membership.entity;

import com.firstclub.membership.enums.Enums.CriteriaType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Stores configurable thresholds for tier promotion.
 * This design means zero Java changes when business changes a threshold:
 * update threshold_value in the DB and redeploy (or live-update with cache eviction).
 */
@Entity
@Table(name = "tier_criteria_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TierCriteriaConfig {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tier_id", nullable = false)
    private MembershipTier tier;

    @Enumerated(EnumType.STRING)
    @Column(name = "criteria_type", nullable = false, length = 30)
    private CriteriaType criteriaType;

    /** Numeric threshold — null for COHORT type. */
    @Column(name = "threshold_value", precision = 12, scale = 2)
    private BigDecimal thresholdValue;

    /** Evaluation window in days — null for COHORT type. */
    @Column(name = "period_days")
    private Integer periodDays;

    /** Cohort identifier string — null for ORDER_COUNT / MONTHLY_SPEND types. */
    @Column(name = "cohort_key", length = 100)
    private String cohortKey;

    @Column(name = "is_active", nullable = false)
    private boolean active;
}
