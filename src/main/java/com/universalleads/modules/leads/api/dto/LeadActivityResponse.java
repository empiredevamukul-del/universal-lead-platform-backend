package com.universalleads.modules.leads.api.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record LeadActivityResponse(
        UUID id,
        UUID leadId,
        UUID actorUserId,
        String action,
        Map<String, Object> beforeData,
        Map<String, Object> afterData,
        Instant createdAt,
        String message
) {
    public LeadActivityResponse(UUID id, UUID leadId, UUID actorUserId, String action,
                                Map<String, Object> beforeData, Map<String, Object> afterData, Instant createdAt) {
        this(id, leadId, actorUserId, action, beforeData, afterData, createdAt, null);
    }
}
