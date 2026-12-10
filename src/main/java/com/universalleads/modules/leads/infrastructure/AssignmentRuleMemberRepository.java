package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.AssignmentRuleMemberEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AssignmentRuleMemberRepository extends JpaRepository<AssignmentRuleMemberEntity, UUID> {

    List<AssignmentRuleMemberEntity> findByTenantIdAndRuleIdOrderByPositionAsc(UUID tenantId, UUID ruleId);

    @Modifying
    @Query("delete from AssignmentRuleMemberEntity m where m.tenantId = :tenantId and m.ruleId = :ruleId")
    void deleteByTenantIdAndRuleId(@Param("tenantId") UUID tenantId, @Param("ruleId") UUID ruleId);
}
