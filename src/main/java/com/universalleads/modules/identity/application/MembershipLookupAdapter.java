package com.universalleads.modules.identity.application;

import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.domain.MembershipEntity;
import com.universalleads.modules.identity.domain.UserAccountEntity;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class MembershipLookupAdapter implements MembershipLookup {

    private final MembershipRepository membershipRepository;
    private final UserAccountRepository userRepository;

    public MembershipLookupAdapter(MembershipRepository membershipRepository,
                                   UserAccountRepository userRepository) {
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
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

    @Override
    public List<MemberInfo> activeMembers(UUID tenantId) {
        if (tenantId == null) {
            return List.of();
        }
        return membershipRepository.findByTenantIdAndStatus(tenantId, MembershipStatus.ACTIVE).stream()
                .map(this::toInfo)
                .flatMap(Optional::stream)
                .toList();
    }

    @Override
    public Optional<MemberInfo> memberInfo(UUID userId, UUID tenantId) {
        if (userId == null || tenantId == null) {
            return Optional.empty();
        }
        return membershipRepository
                .findByTenantIdAndUserIdAndStatus(tenantId, userId, MembershipStatus.ACTIVE)
                .flatMap(this::toInfo);
    }

    private Optional<MemberInfo> toInfo(MembershipEntity membership) {
        return userRepository.findById(membership.getUserId()).map(user ->
                new MemberInfo(user.getId(), user.getFullName(), user.getEmail(),
                        membership.getRole().name(), true, membership.isOnLeave(), membership.isCheckedIn()));
    }
}
