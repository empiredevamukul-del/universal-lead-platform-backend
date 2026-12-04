package com.universalleads.modules.identity.api.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SessionResponse(
        UUID userId,
        String email,
        String fullName,
        UUID activeTenantId,
        List<WorkspaceSummary> workspaces,
        String csrfToken,
        Instant expiresAt,
        boolean workspaceRequired
) {
}
