package com.universalleads.modules.audit.infrastructure;

import com.universalleads.modules.audit.domain.AuditEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditEventRepository extends JpaRepository<AuditEventEntity, UUID> {

    Page<AuditEventEntity> findByTenantIdOrderByCreatedAtDesc(UUID tenantId, Pageable pageable);
}
