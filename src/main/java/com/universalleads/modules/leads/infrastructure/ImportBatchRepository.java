package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.ImportBatchEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ImportBatchRepository extends JpaRepository<ImportBatchEntity, UUID> {

    Optional<ImportBatchEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
