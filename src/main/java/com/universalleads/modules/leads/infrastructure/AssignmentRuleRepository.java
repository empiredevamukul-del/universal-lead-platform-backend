package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.AssignmentRuleEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRuleRepository extends JpaRepository<AssignmentRuleEntity, UUID> {

    List<AssignmentRuleEntity> findByTenantIdOrderByPriorityAscCreatedAtAsc(UUID tenantId);

    List<AssignmentRuleEntity> findByTenantIdAndActiveTrueOrderByPriorityAscCreatedAtAsc(UUID tenantId);

    Optional<AssignmentRuleEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<AssignmentRuleEntity> findByTenantIdAndDefaultRuleTrue(UUID tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AssignmentRuleEntity r where r.id = :id and r.tenantId = :tenantId")
    Optional<AssignmentRuleEntity> findByIdAndTenantIdForUpdate(@Param("id") UUID id,
                                                                @Param("tenantId") UUID tenantId);
}
