package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BulkFollowupRequest(
        @NotEmpty List<UUID> leadIds,
        @NotNull Instant followUpAt,
        @Size(max = 1000) String note
) {
}
