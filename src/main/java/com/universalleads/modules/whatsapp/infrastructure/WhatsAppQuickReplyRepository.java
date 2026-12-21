package com.universalleads.modules.whatsapp.infrastructure;

import com.universalleads.modules.whatsapp.domain.WhatsAppQuickReplyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppQuickReplyRepository extends JpaRepository<WhatsAppQuickReplyEntity, UUID> {

    Optional<WhatsAppQuickReplyEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    List<WhatsAppQuickReplyEntity> findByTenantIdOrderByTitleAsc(UUID tenantId);
}
