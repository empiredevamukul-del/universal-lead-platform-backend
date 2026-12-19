package com.universalleads.modules.leads.infrastructure;

import com.universalleads.modules.leads.domain.LeadEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeadRepository extends JpaRepository<LeadEntity, UUID> {

    Optional<LeadEntity> findByIdAndTenantIdAndStatus(UUID id, UUID tenantId, String status);

    List<LeadEntity> findByTenantIdAndReferredByPartnerIdOrderByCreatedAtDesc(UUID tenantId, UUID partnerId);

    long countByTenantIdAndReferredByPartnerId(UUID tenantId, UUID partnerId);

    @Query("""
            select count(l) from LeadEntity l
            join com.universalleads.modules.leads.domain.PipelineStageEntity s
              on s.id = l.stageId and s.tenantId = l.tenantId
            where l.tenantId = :tenantId and l.referredByPartnerId = :partnerId
              and s.stageType = 'CONVERTED'
            """)
    long countConvertedByPartner(@Param("tenantId") UUID tenantId, @Param("partnerId") UUID partnerId);

    @Query("""
            select l from LeadEntity l
            where l.tenantId = :tenantId and l.status = 'ACTIVE'
              and (l.phone like concat('%', :phoneSuffix) or l.phone = :phone)
            order by l.createdAt desc
            """)
    List<LeadEntity> findByTenantIdAndPhoneSuffix(@Param("tenantId") UUID tenantId,
                                                  @Param("phoneSuffix") String phoneSuffix,
                                                  @Param("phone") String phone);

    Optional<LeadEntity> findByTenantIdAndStatusAndPhone(UUID tenantId, String status, String phone);

    Optional<LeadEntity> findByTenantIdAndStatusAndEmailIgnoreCase(UUID tenantId, String status, String email);

    Optional<LeadEntity> findByTenantIdAndStatusAndSourceIdAndExternalRef(UUID tenantId, String status,
                                                                           UUID sourceId, String externalRef);

    List<LeadEntity> findByTenantIdAndStatusAndOwnerIdIsNullOrderByCreatedAtAsc(UUID tenantId, String status);

    List<LeadEntity> findByStatusAndOwnerIdIsNullOrderByCreatedAtAsc(String status);

    List<LeadEntity> findByTenantIdAndStatusAndIdInOrderByCreatedAtDesc(UUID tenantId, String status,
                                                                         Collection<UUID> ids);

    long countByTenantIdAndStatusAndOwnerIdAndLastActivityAtIsNull(UUID tenantId, String status, UUID ownerId);

    @Query("""
            select l from LeadEntity l
            left join PipelineStageEntity s on s.id = l.stageId and s.tenantId = l.tenantId
            where l.tenantId = :tenantId
              and l.status = 'ACTIVE'
              and (:search = '' or
                   lower(l.name) like lower(concat('%', :search, '%')) or
                   lower(coalesce(l.company, '')) like lower(concat('%', :search, '%')) or
                   lower(coalesce(l.email, '')) like lower(concat('%', :search, '%')) or
                   (:phoneSuffix <> '' and coalesce(l.phone, '') like concat('%', :phoneSuffix)))
              and l.stageId in :stageIds
              and (:sourceFilterActive = false or l.sourceId in :sourceIds)
              and (:campaignFilterActive = false or l.campaignId in :campaignIds)
              and (:ownerFilterActive = false or l.ownerId in :ownerIds or (:includeUnassignedOwner = true and l.ownerId is null))
              and (:unassignedOnly = false or l.ownerId is null)
              and (:untouchedOnly = false or (l.ownerId is not null and l.lastActivityAt is null))
              and l.createdAt >= :dateFrom
              and l.createdAt < :dateTo
              and (:importBatchFilterActive = false or l.importBatchId = :importBatchId)
            order by
              case when :sort = 'createdAsc' then l.createdAt end asc,
              case when :sort = 'createdDesc' then l.createdAt end desc,
              case when :sort = 'nameAsc' then lower(l.name) end asc,
              case when :sort = 'nameDesc' then lower(l.name) end desc,
              case when :sort = 'statusAsc' then s.position end asc,
              case when :sort = 'statusDesc' then s.position end desc,
              l.createdAt desc
            """)
    Page<LeadEntity> searchV2(
            @Param("tenantId") UUID tenantId,
            @Param("search") String search,
            @Param("phoneSuffix") String phoneSuffix,
            @Param("stageIds") Collection<UUID> stageIds,
            @Param("sourceFilterActive") boolean sourceFilterActive,
            @Param("sourceIds") Collection<UUID> sourceIds,
            @Param("campaignFilterActive") boolean campaignFilterActive,
            @Param("campaignIds") Collection<UUID> campaignIds,
            @Param("ownerFilterActive") boolean ownerFilterActive,
            @Param("ownerIds") Collection<UUID> ownerIds,
            @Param("includeUnassignedOwner") boolean includeUnassignedOwner,
            @Param("unassignedOnly") boolean unassignedOnly,
            @Param("untouchedOnly") boolean untouchedOnly,
            @Param("dateFrom") Instant dateFrom,
            @Param("dateTo") Instant dateTo,
            @Param("importBatchFilterActive") boolean importBatchFilterActive,
            @Param("importBatchId") UUID importBatchId,
            @Param("sort") String sort,
            Pageable pageable
    );

    @Query("""
            select
              sum(case when l.ownerId is null then 1 else 0 end),
              sum(case when l.ownerId is not null and l.lastActivityAt is null then 1 else 0 end)
            from LeadEntity l
            where l.tenantId = :tenantId
              and l.status = 'ACTIVE'
              and (:search = '' or
                   lower(l.name) like lower(concat('%', :search, '%')) or
                   lower(coalesce(l.company, '')) like lower(concat('%', :search, '%')) or
                   lower(coalesce(l.email, '')) like lower(concat('%', :search, '%')) or
                   (:phoneSuffix <> '' and coalesce(l.phone, '') like concat('%', :phoneSuffix)))
              and l.stageId in :stageIds
              and (:sourceFilterActive = false or l.sourceId in :sourceIds)
              and (:campaignFilterActive = false or l.campaignId in :campaignIds)
              and (:ownerFilterActive = false or l.ownerId in :ownerIds or (:includeUnassignedOwner = true and l.ownerId is null))
              and l.createdAt >= :dateFrom
              and l.createdAt < :dateTo
              and (:importBatchFilterActive = false or l.importBatchId = :importBatchId)
            """)
    java.util.List<Object[]> countsV2(
            @Param("tenantId") UUID tenantId,
            @Param("search") String search,
            @Param("phoneSuffix") String phoneSuffix,
            @Param("stageIds") Collection<UUID> stageIds,
            @Param("sourceFilterActive") boolean sourceFilterActive,
            @Param("sourceIds") Collection<UUID> sourceIds,
            @Param("campaignFilterActive") boolean campaignFilterActive,
            @Param("campaignIds") Collection<UUID> campaignIds,
            @Param("ownerFilterActive") boolean ownerFilterActive,
            @Param("ownerIds") Collection<UUID> ownerIds,
            @Param("includeUnassignedOwner") boolean includeUnassignedOwner,
            @Param("dateFrom") Instant dateFrom,
            @Param("dateTo") Instant dateTo,
            @Param("importBatchFilterActive") boolean importBatchFilterActive,
            @Param("importBatchId") UUID importBatchId
    );
}
