package com.universalleads.modules.identity.infrastructure;

import com.universalleads.modules.identity.domain.MembershipEntity;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipRole;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository<MembershipEntity, UUID> {

    Optional<MembershipEntity> findByTenantIdAndUserIdAndStatus(UUID tenantId, UUID userId, MembershipStatus status);

    List<MembershipEntity> findByUserIdAndStatus(UUID userId, MembershipStatus status);

    List<MembershipEntity> findByTenantIdAndStatus(UUID tenantId, MembershipStatus status);

    boolean existsByTenantIdAndUserIdAndStatus(UUID tenantId, UUID userId, MembershipStatus status);

    long countByTenantIdAndRoleAndStatus(UUID tenantId, MembershipRole role, MembershipStatus status);

    Optional<MembershipEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
