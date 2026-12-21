package com.universalleads.modules.emailmarketing.infrastructure;

import com.universalleads.modules.emailmarketing.domain.EmailContactEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmailContactRepository extends JpaRepository<EmailContactEntity, UUID> {

    Optional<EmailContactEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    boolean existsByTenantIdAndEmailIgnoreCase(UUID tenantId, String email);

    @Query("""
            select c from EmailContactEntity c
            where c.tenantId = :tenantId
              and (:search = '' or lower(c.name) like lower(concat('%', :search, '%'))
                   or lower(c.email) like lower(concat('%', :search, '%')))
              and (:statusFilterActive = false or c.status in :statuses)
              and (:listFilterActive = false or c.listName in :lists)
              and (:campaignFilterActive = false or c.campaignName in :campaigns)
              and c.createdAt >= :dateFrom and c.createdAt < :dateTo
            order by c.createdAt desc
            """)
    Page<EmailContactEntity> search(@Param("tenantId") UUID tenantId,
                                    @Param("search") String search,
                                    @Param("statusFilterActive") boolean statusFilterActive,
                                    @Param("statuses") List<String> statuses,
                                    @Param("listFilterActive") boolean listFilterActive,
                                    @Param("lists") List<String> lists,
                                    @Param("campaignFilterActive") boolean campaignFilterActive,
                                    @Param("campaigns") List<String> campaigns,
                                    @Param("dateFrom") Instant dateFrom,
                                    @Param("dateTo") Instant dateTo,
                                    Pageable pageable);

    @Query("select c.status as status, count(c) as c from EmailContactEntity c where c.tenantId = :tenantId group by c.status")
    List<StatusCount> countByStatus(@Param("tenantId") UUID tenantId);

    @Query("select distinct c.listName from EmailContactEntity c where c.tenantId = :tenantId order by c.listName asc")
    List<String> findListNames(@Param("tenantId") UUID tenantId);

    @Query("select distinct c.campaignName from EmailContactEntity c where c.tenantId = :tenantId and c.campaignName is not null order by c.campaignName asc")
    List<String> findCampaignNames(@Param("tenantId") UUID tenantId);

    interface StatusCount {
        String getStatus();
        long getC();
    }
}
