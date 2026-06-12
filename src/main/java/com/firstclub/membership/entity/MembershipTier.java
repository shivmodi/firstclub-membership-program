package com.firstclub.membership.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Entity
@Table(name = "membership_tier")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MembershipTier {

    @Id
    @Column(name = "id", length = 36)
    private String id;

    @Column(name = "name", nullable = false, unique = true, length = 20)
    private String name;

    /**
     * Rank is used for upgrade/downgrade validation.
     * Silver=1, Gold=2, Platinum=3.
     * Higher rank = more premium tier.
     */
    @Column(name = "tier_rank", nullable = false, unique = true)
    private int rank;

    @Column(name = "description", nullable = false)
    private String description;

    @OneToMany(mappedBy = "tier", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<BenefitConfig> benefits;

    @OneToMany(mappedBy = "tier", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<TierCriteriaConfig> criteriaConfigs;
}
