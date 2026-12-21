package com.universalleads.modules.leads.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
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
        Instant updatedAt,
        String company,
        UUID sourceId,
        String sourceName,
        UUID campaignId,
        String campaignName,
        String externalRef,
        Map<String, Object> formAnswers,
        String priority,
        Instant assignedAt,
        UUID assignmentRuleId,
        Instant nextFollowupAt,
        String followUpNote,
        Instant lastActivityAt,
        Instant convertedAt,
        String lostReason,
        UUID importBatchId,
        String site,
        String stageName,
        String stageType,
        String ownerName,
        java.util.UUID referredByPartnerId
) {
    public LeadResponse(UUID id, UUID tenantId, UUID pipelineId, UUID stageId, UUID ownerId, String name,
                        String phone, String email, BigDecimal budgetMin, BigDecimal budgetMax, String currency,
                        String preferredLocation, String status, Instant createdAt, Instant updatedAt) {
        this(id, tenantId, pipelineId, stageId, ownerId, name, phone, email, budgetMin, budgetMax, currency,
                preferredLocation, status, createdAt, updatedAt, null, null, null, null, null, null,
                Map.of(), "MEDIUM", null, null, null, null, null, null, null, null, null, null, null, null, null);
    }
}
