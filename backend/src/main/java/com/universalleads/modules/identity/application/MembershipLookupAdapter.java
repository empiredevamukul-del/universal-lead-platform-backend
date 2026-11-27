package com.universalleads.modules.identity.application;

import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
public class MembershipLookupAdapter implements MembershipLookup {

    private final MembershipRepository membershipRepository;

    public MembershipLookupAdapter(MembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }

    @Override
    public Optional<String> activeRole(UUID userId, UUID tenantId) {
        return membershipRepository
                .findByTenantIdAndUserIdAndStatus(tenantId, userId, MembershipStatus.ACTIVE)
                .map(membership -> membership.getRole().name());
    }

    @Override
    public boolean isActiveMember(UUID userId, UUID tenantId) {
        if (userId == null || tenantId == null) {
            return false;
        }
        return membershipRepository.existsByTenantIdAndUserIdAndStatus(
                tenantId, userId, MembershipStatus.ACTIVE);
    }
}
