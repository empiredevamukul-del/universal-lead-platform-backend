package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.WebhookEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WebhookEventRepository extends JpaRepository<WebhookEventEntity, UUID> {

    Optional<WebhookEventEntity> findByTenantIdAndProviderAndExternalRef(UUID tenantId, String provider,
                                                                          String externalRef);

    Optional<WebhookEventEntity> findFirstByTenantIdAndProviderOrderByCreatedAtDesc(UUID tenantId, String provider);
}
