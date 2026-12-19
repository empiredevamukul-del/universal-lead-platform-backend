package com.universalleads.modules.followups.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public final class FollowUpDtos {

    private FollowUpDtos() {
    }

    public record FollowUpResponse(
            UUID id,
            UUID leadId,
            String leadName,
            String leadEmail,
            String leadPhone,
            String subject,
            String type,
            UUID assignedUserId,
            String assignedName,
            Instant scheduledAt,
            String status,
            String note,
            boolean overdue,
            Instant completedAt,
            Instant createdAt
    ) {
    }

    public record FollowUpCountsResponse(long total, long pending, long done, long missed) {
    }

    public record CreateFollowUpRequest(
            @NotNull UUID leadId,
            @NotNull Instant scheduledAt,
            String subject,
            String type,
            UUID assignedUserId,
            String note
    ) {
    }

    public record RescheduleFollowUpRequest(
            @NotNull Instant scheduledAt
    ) {
    }

    public record AssignFollowUpRequest(
            UUID assignedUserId
    ) {
    }

    public record UpdateFollowUpRequest(
            @NotBlank String subject,
            @NotBlank String type,
            @NotNull Instant scheduledAt,
            String note
    ) {
    }
}
