package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.LeadActivityEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LeadActivityRepository extends JpaRepository<LeadActivityEntity, UUID> {

    List<LeadActivityEntity> findByTenantIdAndLeadIdOrderByCreatedAtDesc(UUID tenantId, UUID leadId);
}
