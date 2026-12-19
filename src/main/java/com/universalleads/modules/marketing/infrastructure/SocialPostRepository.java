package com.universalleads.modules.marketing.infrastructure;

import com.universalleads.modules.marketing.domain.SocialPostEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface SocialPostRepository extends JpaRepository<SocialPostEntity, UUID> {

    Optional<SocialPostEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("""
            select p from SocialPostEntity p
            where p.tenantId = :tenantId
              and (:typeFilterActive = false or p.postType = :postType)
              and p.entryDate >= :dateFrom and p.entryDate <= :dateTo
            order by p.entryDate desc, p.createdAt desc
            """)
    Page<SocialPostEntity> search(@Param("tenantId") UUID tenantId,
                                  @Param("typeFilterActive") boolean typeFilterActive,
                                  @Param("postType") String postType,
                                  @Param("dateFrom") LocalDate dateFrom,
                                  @Param("dateTo") LocalDate dateTo,
                                  Pageable pageable);
}
