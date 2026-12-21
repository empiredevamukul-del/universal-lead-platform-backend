package com.universalleads.modules.capartners.infrastructure;

import com.universalleads.modules.capartners.domain.CaCommissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CaCommissionRepository extends JpaRepository<CaCommissionEntity, UUID> {

    Optional<CaCommissionEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    List<CaCommissionEntity> findByTenantIdAndPartnerIdOrderByEntryDateDesc(UUID tenantId, UUID partnerId);
}
