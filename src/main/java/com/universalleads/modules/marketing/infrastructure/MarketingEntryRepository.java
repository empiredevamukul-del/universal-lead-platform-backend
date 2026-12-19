package com.universalleads.modules.marketing.infrastructure;

import com.universalleads.modules.marketing.domain.MarketingEntryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketingEntryRepository extends JpaRepository<MarketingEntryEntity, UUID> {

    Optional<MarketingEntryEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("""
            select e from MarketingEntryEntity e
            where e.tenantId = :tenantId and e.channel = :channel
              and (:campaign = '' or lower(e.campaignName) like lower(concat('%', :campaign, '%')))
              and e.entryDate >= :dateFrom and e.entryDate <= :dateTo
            order by e.entryDate desc, e.createdAt desc
            """)
    Page<MarketingEntryEntity> search(@Param("tenantId") UUID tenantId,
                                      @Param("channel") String channel,
                                      @Param("campaign") String campaign,
                                      @Param("dateFrom") LocalDate dateFrom,
                                      @Param("dateTo") LocalDate dateTo,
                                      Pageable pageable);

    @Query("select distinct e.campaignName from MarketingEntryEntity e where e.tenantId = :tenantId and e.channel = :channel order by e.campaignName asc")
    List<String> findCampaignNames(@Param("tenantId") UUID tenantId, @Param("channel") String channel);
}
