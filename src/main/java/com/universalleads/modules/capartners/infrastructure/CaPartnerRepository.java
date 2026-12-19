package com.universalleads.modules.capartners.infrastructure;

import com.universalleads.modules.capartners.domain.CaPartnerEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CaPartnerRepository extends JpaRepository<CaPartnerEntity, UUID> {

    Optional<CaPartnerEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("""
            select p from CaPartnerEntity p
            where p.tenantId = :tenantId
              and (:search = '' or lower(p.name) like lower(concat('%', :search, '%'))
                   or lower(coalesce(p.firmName, '')) like lower(concat('%', :search, '%'))
                   or lower(coalesce(p.city, '')) like lower(concat('%', :search, '%'))
                   or lower(coalesce(p.specialization, '')) like lower(concat('%', :search, '%')))
              and (:cityFilterActive = false or lower(coalesce(p.city, '')) = lower(:city))
              and (:statusFilterActive = false or p.status = :status)
            order by p.name asc
            """)
    Page<CaPartnerEntity> search(@Param("tenantId") UUID tenantId,
                                 @Param("search") String search,
                                 @Param("cityFilterActive") boolean cityFilterActive,
                                 @Param("city") String city,
                                 @Param("statusFilterActive") boolean statusFilterActive,
                                 @Param("status") String status,
                                 Pageable pageable);

    @Query("select distinct p.city from CaPartnerEntity p where p.tenantId = :tenantId and p.city is not null order by p.city asc")
    List<String> findCities(@Param("tenantId") UUID tenantId);

    @Query("select p.status as status, count(p) as c from CaPartnerEntity p where p.tenantId = :tenantId group by p.status")
    List<StatusCount> countByStatus(@Param("tenantId") UUID tenantId);

    interface StatusCount {
        String getStatus();
        long getC();
    }
}
