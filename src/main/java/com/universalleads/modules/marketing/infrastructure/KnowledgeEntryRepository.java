package com.universalleads.modules.marketing.infrastructure;

import com.universalleads.modules.marketing.domain.KnowledgeEntryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface KnowledgeEntryRepository extends JpaRepository<KnowledgeEntryEntity, UUID> {

    Optional<KnowledgeEntryEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("""
            select k from KnowledgeEntryEntity k
            where k.tenantId = :tenantId
              and (:search = '' or lower(k.title) like lower(concat('%', :search, '%'))
                   or lower(k.category) like lower(concat('%', :search, '%'))
                   or lower(k.content) like lower(concat('%', :search, '%')))
            order by k.updatedAt desc
            """)
    Page<KnowledgeEntryEntity> search(@Param("tenantId") UUID tenantId,
                                      @Param("search") String search,
                                      Pageable pageable);
}
