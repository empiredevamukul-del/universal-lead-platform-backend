package com.universalleads.modules.audit.api.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditEventResponse(
        UUID id,
        UUID tenantId,
        UUID actorUserId,
        String action,
        String entityType,
        UUID entityId,
        Instant createdAt
) {
}
