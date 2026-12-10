package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record BulkStatusRequest(
        @NotEmpty List<UUID> leadIds,
        @NotNull UUID stageId,
        @Size(max = 500) String lostReason
) {
}
