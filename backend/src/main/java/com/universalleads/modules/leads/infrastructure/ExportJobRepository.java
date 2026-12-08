package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.ExportJobEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ExportJobRepository extends JpaRepository<ExportJobEntity, UUID> {

    Optional<ExportJobEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
