package com.universalleads.modules.whatsapp.infrastructure;

import com.universalleads.modules.whatsapp.domain.WhatsAppAutomationRunEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.UUID;

public interface WhatsAppAutomationRunRepository extends JpaRepository<WhatsAppAutomationRunEntity, UUID> {

    Page<WhatsAppAutomationRunEntity> findByTenantIdOrderByStartedAtDesc(UUID tenantId, Pageable pageable);

    long countByTenantIdAndAutomationIdAndLeadIdAndStartedAtAfter(UUID tenantId, UUID automationId, UUID leadId, Instant after);
}
