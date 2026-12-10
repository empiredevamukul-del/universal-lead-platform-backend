package com.universalleads.modules.authorization.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipLookup {

    record MemberInfo(UUID userId, String fullName, String email, String role,
                      boolean active, boolean onLeave, boolean checkedIn) {
    }

    Optional<String> activeRole(UUID userId, UUID tenantId);

    boolean isActiveMember(UUID userId, UUID tenantId);

    default List<MemberInfo> activeMembers(UUID tenantId) {
        return List.of();
    }

    default Optional<MemberInfo> memberInfo(UUID userId, UUID tenantId) {
        return Optional.empty();
    }
}
