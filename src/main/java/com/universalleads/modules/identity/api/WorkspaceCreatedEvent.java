package com.universalleads.modules.identity.api;

import java.time.Instant;
import java.util.UUID;

public record WorkspaceCreatedEvent(
        UUID tenantId,
        UUID ownerUserId,
        String name,
        String slug,
        String timezone,
        String locale,
        Instant occurredAt
) {
}
