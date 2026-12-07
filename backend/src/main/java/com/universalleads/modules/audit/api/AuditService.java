package com.universalleads.modules.audit.api;

import java.util.Map;
import java.util.UUID;

public interface AuditService {

    void record(UUID tenantId, UUID actorUserId, String action, String entityType, UUID entityId,
                Map<String, Object> before, Map<String, Object> after, UUID correlationId);
}
