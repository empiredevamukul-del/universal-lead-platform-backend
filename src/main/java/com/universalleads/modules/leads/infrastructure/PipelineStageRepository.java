package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.PipelineStageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PipelineStageRepository extends JpaRepository<PipelineStageEntity, UUID> {

    List<PipelineStageEntity> findByTenantId(UUID tenantId);

    List<PipelineStageEntity> findByTenantIdAndPipelineIdOrderByPositionAsc(UUID tenantId, UUID pipelineId);

    Optional<PipelineStageEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<PipelineStageEntity> findByIdAndTenantIdAndPipelineId(UUID id, UUID tenantId, UUID pipelineId);

    Optional<PipelineStageEntity> findTopByTenantIdAndPipelineIdOrderByPositionDesc(UUID tenantId, UUID pipelineId);

    boolean existsByTenantIdAndPipelineIdAndPosition(UUID tenantId, UUID pipelineId, int position);

    boolean existsByTenantIdAndPipelineIdAndPositionAndIdNot(UUID tenantId, UUID pipelineId, int position, UUID id);

    boolean existsByTenantIdAndPipelineIdAndNameIgnoreCase(UUID tenantId, UUID pipelineId, String name);

    boolean existsByTenantIdAndPipelineIdAndNameIgnoreCaseAndIdNot(UUID tenantId, UUID pipelineId, String name, UUID id);
}
