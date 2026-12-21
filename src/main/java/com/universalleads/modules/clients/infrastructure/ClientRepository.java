package com.universalleads.modules.clients.infrastructure;

import com.universalleads.modules.clients.domain.ClientEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClientRepository extends JpaRepository<ClientEntity, UUID> {

    Optional<ClientEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<ClientEntity> findByTenantIdAndLeadId(UUID tenantId, UUID leadId);

    boolean existsByTenantIdAndLeadId(UUID tenantId, UUID leadId);

    @Query("""
            select c from ClientEntity c
            where c.tenantId = :tenantId
              and (:employeeOnly = false or c.assignedUserId = :currentUserId)
              and (:assigneeFilterActive = false or c.assignedUserId in :assigneeIds)
              and (:search = '' or lower(c.name) like lower(concat('%', :search, '%'))
                   or lower(coalesce(c.email, '')) like lower(concat('%', :search, '%'))
                   or coalesce(c.phone, '') like concat('%', :search, '%')
                   or lower(coalesce(c.company, '')) like lower(concat('%', :search, '%')))
            order by c.convertedAt desc
            """)
    Page<ClientEntity> search(@Param("tenantId") UUID tenantId,
                              @Param("employeeOnly") boolean employeeOnly,
                              @Param("currentUserId") UUID currentUserId,
                              @Param("assigneeFilterActive") boolean assigneeFilterActive,
                              @Param("assigneeIds") List<UUID> assigneeIds,
                              @Param("search") String search,
                              Pageable pageable);
}
