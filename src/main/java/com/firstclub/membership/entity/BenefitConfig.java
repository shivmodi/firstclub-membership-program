package com.firstclub.membership.entity;

import com.firstclub.membership.enums.Enums.BenefitType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Per-tier benefit configuration.
 * value is null for boolean benefits (FREE_DELIVERY, EARLY_ACCESS, etc.)
 * value is set for numeric benefits (DISCOUNT_PERCENTAGE = 10.00 means 10%).
 */
@Entity
@Table(name = "benefit_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BenefitConfig {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tier_id", nullable = false)
    private MembershipTier tier;

    @Enumerated(EnumType.STRING)
    @Column(name = "benefit_type", nullable = false, length = 50)
    private BenefitType benefitType;

    /** Numeric value for quantitative benefits; null for boolean flags. */
    @Column(name = "benefit_value", precision = 10, scale = 2)
    private BigDecimal value;

    @Column(name = "is_active", nullable = false)
    private boolean active;
}
