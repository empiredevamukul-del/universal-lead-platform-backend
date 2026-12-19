package com.universalleads.modules.visitingcards.infrastructure;

import com.universalleads.modules.visitingcards.domain.VisitingCardEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VisitingCardRepository extends JpaRepository<VisitingCardEntity, UUID> {

    Optional<VisitingCardEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<VisitingCardEntity> findBySlugAndActiveTrue(String slug);

    boolean existsBySlug(String slug);

    List<VisitingCardEntity> findByTenantIdOrderByNameAsc(UUID tenantId);
}
