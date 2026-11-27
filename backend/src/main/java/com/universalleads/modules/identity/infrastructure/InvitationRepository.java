package com.universalleads.modules.identity.infrastructure;

import com.universalleads.modules.identity.domain.InvitationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<InvitationEntity, UUID> {

    Optional<InvitationEntity> findByTokenHash(String tokenHash);

    boolean existsByTenantIdAndEmailAndAcceptedAtIsNullAndRevokedAtIsNull(UUID tenantId, String email);
}
