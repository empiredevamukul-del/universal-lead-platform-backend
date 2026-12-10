package com.universalleads.modules.identity.infrastructure;

import com.universalleads.modules.identity.domain.TenantEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TenantRepository extends JpaRepository<TenantEntity, UUID> {

    boolean existsBySlugIgnoreCase(String slug);
}
