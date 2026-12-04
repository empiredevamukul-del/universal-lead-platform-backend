package com.universalleads.modules.identity.api.dto;

import java.time.Instant;
import java.util.UUID;

public record InvitationResponse(
        UUID id,
        UUID tenantId,
        String email,
        String role,
        String token,
        Instant expiresAt
) {
}
