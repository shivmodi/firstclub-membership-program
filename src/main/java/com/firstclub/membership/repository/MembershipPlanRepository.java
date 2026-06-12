package com.firstclub.membership.repository;

import com.firstclub.membership.entity.MembershipPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MembershipPlanRepository extends JpaRepository<MembershipPlan, String> {
    List<MembershipPlan> findByActiveTrue();
    Optional<MembershipPlan> findByIdAndActiveTrue(String id);
}
