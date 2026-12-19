package com.universalleads.modules.whatsapp.infrastructure;

import com.universalleads.modules.whatsapp.domain.WhatsAppTemplateEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppTemplateRepository extends JpaRepository<WhatsAppTemplateEntity, UUID> {

    Optional<WhatsAppTemplateEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<WhatsAppTemplateEntity> findByTenantIdAndNameIgnoreCase(UUID tenantId, String name);

    List<WhatsAppTemplateEntity> findByTenantIdOrderByNameAsc(UUID tenantId);
}
