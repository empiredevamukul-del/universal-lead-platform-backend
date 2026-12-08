package com.universalleads.modules.identity.api.dto;

import java.util.UUID;

public record MemberResponse(
        UUID membershipId,
        UUID userId,
        String email,
        String fullName,
        String role,
        String status,
        boolean onLeave,
        boolean checkedIn
) {
    public MemberResponse(UUID membershipId, UUID userId, String email, String fullName, String role, String status) {
        this(membershipId, userId, email, fullName, role, status, false, true);
    }
}
