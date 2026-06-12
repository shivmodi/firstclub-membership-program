package com.firstclub.membership.repository;

import com.firstclub.membership.entity.TierCriteriaConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TierCriteriaConfigRepository extends JpaRepository<TierCriteriaConfig, String> {
    List<TierCriteriaConfig> findByTierIdAndActiveTrue(String tierId);
    List<TierCriteriaConfig> findByActiveTrue();
}
