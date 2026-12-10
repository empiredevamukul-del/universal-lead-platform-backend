package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.PipelineEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PipelineRepository extends JpaRepository<PipelineEntity, UUID> {

    List<PipelineEntity> findByTenantIdAndStatusOrderByNameAsc(UUID tenantId, String status);

    List<PipelineEntity> findByTenantIdOrderByCreatedAtAsc(UUID tenantId);

    Optional<PipelineEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    boolean existsByTenantIdAndNameIgnoreCase(UUID tenantId, String name);
}
