package com.universalleads.modules.whatsapp.infrastructure;

import com.universalleads.modules.whatsapp.domain.WhatsAppContactEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WhatsAppContactRepository extends JpaRepository<WhatsAppContactEntity, UUID> {

    Optional<WhatsAppContactEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<WhatsAppContactEntity> findByTenantIdAndPhone(UUID tenantId, String phone);

    @Query("""
            select c from WhatsAppContactEntity c
            left join com.universalleads.modules.leads.domain.LeadEntity l
                   on l.id = c.leadId and l.tenantId = c.tenantId
            where c.tenantId = :tenantId
              and (:employeeOnly = false or c.assignedUserId = :currentUserId or c.assignedUserId is null)
              and (:filter = 'ALL'
                   or (:filter = 'UNREAD' and c.unreadCount > 0)
                   or (:filter = 'MINE' and c.assignedUserId = :currentUserId)
                   or (:filter = 'UNASSIGNED' and c.assignedUserId is null))
              and (:search = '' or lower(coalesce(c.displayName, '')) like lower(concat('%', :search, '%'))
                   or c.phone like concat('%', :search, '%')
                   or lower(coalesce(l.name, '')) like lower(concat('%', :search, '%')))
            order by c.lastMessageAt desc, c.createdAt desc
            """)
    Page<WhatsAppContactEntity> search(@Param("tenantId") UUID tenantId,
                                       @Param("employeeOnly") boolean employeeOnly,
                                       @Param("currentUserId") UUID currentUserId,
                                       @Param("filter") String filter,
                                       @Param("search") String search,
                                       Pageable pageable);

    @Query("select coalesce(sum(c.unreadCount), 0) from WhatsAppContactEntity c where c.tenantId = :tenantId")
    long sumUnread(@Param("tenantId") UUID tenantId);

    List<WhatsAppContactEntity> findByTenantIdAndDoNotContactFalse(UUID tenantId);

    Optional<WhatsAppContactEntity> findByTenantIdAndLeadId(UUID tenantId, UUID leadId);
}
