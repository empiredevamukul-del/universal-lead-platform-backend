package com.universalleads.modules.identity.api.dto;

import java.util.UUID;

public record MemberResponse(
        UUID membershipId,
        UUID userId,
        String email,
        String fullName,
        String role,
        String status
) {
}
