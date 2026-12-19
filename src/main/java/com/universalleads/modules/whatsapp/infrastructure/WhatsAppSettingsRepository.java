package com.universalleads.modules.whatsapp.infrastructure;

import com.universalleads.modules.whatsapp.domain.WhatsAppSettingsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WhatsAppSettingsRepository extends JpaRepository<WhatsAppSettingsEntity, UUID> {

    Optional<WhatsAppSettingsEntity> findByTenantId(UUID tenantId);

    Optional<WhatsAppSettingsEntity> findByPhoneNumberId(String phoneNumberId);

    Optional<WhatsAppSettingsEntity> findByWebhookVerifyToken(String webhookVerifyToken);
}
