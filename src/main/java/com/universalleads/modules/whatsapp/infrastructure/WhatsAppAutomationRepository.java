package com.universalleads.modules.whatsapp.infrastructure;

import com.universalleads.modules.whatsapp.domain.WhatsAppAutomationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppAutomationRepository extends JpaRepository<WhatsAppAutomationEntity, UUID> {

    Optional<WhatsAppAutomationEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    List<WhatsAppAutomationEntity> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    List<WhatsAppAutomationEntity> findByTenantIdAndActiveTrueAndTriggerType(UUID tenantId, String triggerType);

    List<WhatsAppAutomationEntity> findByTenantIdAndActiveTrue(UUID tenantId);

    List<WhatsAppAutomationEntity> findByActiveTrueAndTriggerType(String triggerType);
}
