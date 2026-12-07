package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.LeadEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface LeadRepository extends JpaRepository<LeadEntity, UUID> {

    Optional<LeadEntity> findByIdAndTenantIdAndStatus(UUID id, UUID tenantId, String status);

    @Query("""
            select l from LeadEntity l
            where l.tenantId = :tenantId
              and l.status = 'ACTIVE'
              and (:search is null or :search = '' or
                   lower(l.name) like lower(concat('%', :search, '%')) or
                   lower(coalesce(l.phone, '')) like lower(concat('%', :search, '%')) or
                   lower(coalesce(l.email, '')) like lower(concat('%', :search, '%')))
              and (:stageId is null or l.stageId = :stageId)
              and (:unassigned = false or l.ownerId is null)
              and (:ownerId is null or l.ownerId = :ownerId)
            """)
    Page<LeadEntity> search(
            @Param("tenantId") UUID tenantId,
            @Param("search") String search,
            @Param("stageId") UUID stageId,
            @Param("ownerId") UUID ownerId,
            @Param("unassigned") boolean unassigned,
            Pageable pageable
    );
}
