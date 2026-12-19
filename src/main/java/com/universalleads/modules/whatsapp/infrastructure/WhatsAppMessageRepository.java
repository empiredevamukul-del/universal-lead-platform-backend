package com.universalleads.modules.whatsapp.infrastructure;

import com.universalleads.modules.whatsapp.domain.WhatsAppMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppMessageRepository extends JpaRepository<WhatsAppMessageEntity, UUID> {

    List<WhatsAppMessageEntity> findByTenantIdAndContactIdOrderByCreatedAtAsc(UUID tenantId, UUID contactId);

    Optional<WhatsAppMessageEntity> findFirstByTenantIdAndContactIdOrderByCreatedAtDesc(UUID tenantId, UUID contactId);

    Optional<WhatsAppMessageEntity> findByTenantIdAndWaMessageId(UUID tenantId, String waMessageId);
}
