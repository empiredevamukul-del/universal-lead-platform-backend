package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.LeadSourceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadSourceRepository extends JpaRepository<LeadSourceEntity, UUID> {

    List<LeadSourceEntity> findByTenantIdOrderByNameAsc(UUID tenantId);

    List<LeadSourceEntity> findByTenantIdAndActiveTrueOrderByNameAsc(UUID tenantId);

    Optional<LeadSourceEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<LeadSourceEntity> findByTenantIdAndNameIgnoreCase(UUID tenantId, String name);

    boolean existsByTenantIdAndNameIgnoreCase(UUID tenantId, String name);

    boolean existsByTenantIdAndNameIgnoreCaseAndIdNot(UUID tenantId, String name, UUID id);
}
