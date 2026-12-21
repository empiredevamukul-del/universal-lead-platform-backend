package com.universalleads.modules.followups.infrastructure;

import com.universalleads.modules.followups.domain.FollowUpEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FollowUpRepository extends JpaRepository<FollowUpEntity, UUID> {

    Optional<FollowUpEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    List<FollowUpEntity> findByTenantIdAndLeadIdOrderByScheduledAtAsc(UUID tenantId, UUID leadId);

    List<FollowUpEntity> findByStatusAndScheduledAtBefore(String status, Instant before);

    Optional<FollowUpEntity> findFirstByTenantIdAndLeadIdAndStatusOrderByScheduledAtAsc(
            UUID tenantId, UUID leadId, String status);

    @Query("""
            select f from FollowUpEntity f
            left join com.universalleads.modules.leads.domain.LeadEntity l
                   on l.id = f.leadId and l.tenantId = f.tenantId
            where f.tenantId = :tenantId
              and (:employeeOnly = false or f.assignedUserId = :currentUserId)
              and (:assigneeFilterActive = false or f.assignedUserId in :assigneeIds)
              and (:statusFilter = 'ALL'
                   or (:statusFilter = 'DONE' and f.status = 'DONE')
                   or (:statusFilter = 'PENDING' and f.status = 'PENDING' and f.scheduledAt >= :now)
                   or (:statusFilter = 'MISSED' and f.status = 'PENDING' and f.scheduledAt < :now))
              and (:typeFilterActive = false or lower(f.type) = lower(:typeFilter))
              and f.scheduledAt >= :dateFrom and f.scheduledAt < :dateTo
              and (:search = '' or lower(f.subject) like lower(concat('%', :search, '%'))
                   or lower(coalesce(l.name, '')) like lower(concat('%', :search, '%'))
                   or lower(coalesce(l.email, '')) like lower(concat('%', :search, '%'))
                   or coalesce(l.phone, '') like concat('%', :search, '%'))
            order by f.scheduledAt asc
            """)
    Page<FollowUpEntity> search(@Param("tenantId") UUID tenantId,
                                @Param("employeeOnly") boolean employeeOnly,
                                @Param("currentUserId") UUID currentUserId,
                                @Param("assigneeFilterActive") boolean assigneeFilterActive,
                                @Param("assigneeIds") List<UUID> assigneeIds,
                                @Param("statusFilter") String statusFilter,
                                @Param("now") Instant now,
                                @Param("typeFilterActive") boolean typeFilterActive,
                                @Param("typeFilter") String typeFilter,
                                @Param("dateFrom") Instant dateFrom,
                                @Param("dateTo") Instant dateTo,
                                @Param("search") String search,
                                Pageable pageable);

    @Query("""
            select f.status as status, count(f) as c from FollowUpEntity f
            left join com.universalleads.modules.leads.domain.LeadEntity l
                   on l.id = f.leadId and l.tenantId = f.tenantId
            where f.tenantId = :tenantId
              and (:employeeOnly = false or f.assignedUserId = :currentUserId)
              and (:assigneeFilterActive = false or f.assignedUserId in :assigneeIds)
              and (:typeFilterActive = false or lower(f.type) = lower(:typeFilter))
              and f.scheduledAt >= :dateFrom and f.scheduledAt < :dateTo
              and (:search = '' or lower(f.subject) like lower(concat('%', :search, '%'))
                   or lower(coalesce(l.name, '')) like lower(concat('%', :search, '%'))
                   or lower(coalesce(l.email, '')) like lower(concat('%', :search, '%'))
                   or coalesce(l.phone, '') like concat('%', :search, '%'))
            group by f.status
            """)
    List<StatusCount> countByStatus(@Param("tenantId") UUID tenantId,
                                    @Param("employeeOnly") boolean employeeOnly,
                                    @Param("currentUserId") UUID currentUserId,
                                    @Param("assigneeFilterActive") boolean assigneeFilterActive,
                                    @Param("assigneeIds") List<UUID> assigneeIds,
                                    @Param("typeFilterActive") boolean typeFilterActive,
                                    @Param("typeFilter") String typeFilter,
                                    @Param("dateFrom") Instant dateFrom,
                                    @Param("dateTo") Instant dateTo,
                                    @Param("search") String search);

    @Query("""
            select count(f) from FollowUpEntity f
            left join com.universalleads.modules.leads.domain.LeadEntity l
                   on l.id = f.leadId and l.tenantId = f.tenantId
            where f.tenantId = :tenantId
              and (:employeeOnly = false or f.assignedUserId = :currentUserId)
              and (:assigneeFilterActive = false or f.assignedUserId in :assigneeIds)
              and (:statusFilter = 'ALL'
                   or (:statusFilter = 'DONE' and f.status = 'DONE')
                   or (:statusFilter = 'PENDING' and f.status = 'PENDING' and f.scheduledAt >= :now)
                   or (:statusFilter = 'MISSED' and f.status = 'PENDING' and f.scheduledAt < :now))
              and (:typeFilterActive = false or lower(f.type) = lower(:typeFilter))
              and f.scheduledAt >= :dateFrom and f.scheduledAt < :dateTo
              and (:search = '' or lower(f.subject) like lower(concat('%', :search, '%'))
                   or lower(coalesce(l.name, '')) like lower(concat('%', :search, '%'))
                   or lower(coalesce(l.email, '')) like lower(concat('%', :search, '%'))
                   or coalesce(l.phone, '') like concat('%', :search, '%'))
            """)
    long countFiltered(@Param("tenantId") UUID tenantId,
                       @Param("employeeOnly") boolean employeeOnly,
                       @Param("currentUserId") UUID currentUserId,
                       @Param("assigneeFilterActive") boolean assigneeFilterActive,
                       @Param("assigneeIds") List<UUID> assigneeIds,
                       @Param("statusFilter") String statusFilter,
                       @Param("now") Instant now,
                       @Param("typeFilterActive") boolean typeFilterActive,
                       @Param("typeFilter") String typeFilter,
                       @Param("dateFrom") Instant dateFrom,
                       @Param("dateTo") Instant dateTo,
                       @Param("search") String search);

    interface StatusCount {
        String getStatus();
        long getC();
    }
}
