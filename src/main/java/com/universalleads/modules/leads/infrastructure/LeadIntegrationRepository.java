package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.LeadIntegrationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadIntegrationRepository extends JpaRepository<LeadIntegrationEntity, UUID> {

    Optional<LeadIntegrationEntity> findByTenantIdAndProvider(UUID tenantId, String provider);

    List<LeadIntegrationEntity> findByTenantIdOrderByProviderAsc(UUID tenantId);
}
