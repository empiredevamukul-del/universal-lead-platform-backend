package com.universalleads.modules.identity.api.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Public, read-only view of a pending invitation so the invite page can show which
 * workspace and role the token grants before the user signs in or registers.
 */
public record InvitationPreviewResponse(
        UUID invitationId,
        UUID tenantId,
        String workspaceName,
        String workspaceSlug,
        String email,
        String role,
        Instant expiresAt
) {
}
