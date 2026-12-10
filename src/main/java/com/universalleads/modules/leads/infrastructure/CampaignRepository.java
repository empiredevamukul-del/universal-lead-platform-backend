package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.CampaignEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CampaignRepository extends JpaRepository<CampaignEntity, UUID> {

    List<CampaignEntity> findByTenantIdOrderByNameAsc(UUID tenantId);

    List<CampaignEntity> findByTenantIdAndSourceIdOrderByNameAsc(UUID tenantId, UUID sourceId);

    Optional<CampaignEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<CampaignEntity> findByTenantIdAndSourceIdAndNameIgnoreCase(UUID tenantId, UUID sourceId, String name);

    Optional<CampaignEntity> findByTenantIdAndExternalId(UUID tenantId, String externalId);
}
