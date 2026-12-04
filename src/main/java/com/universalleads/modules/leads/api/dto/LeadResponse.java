package com.universalleads.modules.leads.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LeadResponse(
        UUID id,
        UUID tenantId,
        UUID pipelineId,
        UUID stageId,
        UUID ownerId,
        String name,
        String phone,
        String email,
        BigDecimal budgetMin,
        BigDecimal budgetMax,
        String currency,
        String preferredLocation,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
}
