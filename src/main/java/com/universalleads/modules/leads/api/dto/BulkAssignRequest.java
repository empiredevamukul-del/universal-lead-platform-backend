package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record BulkAssignRequest(
        @NotEmpty List<UUID> leadIds,
        UUID ownerId,
        List<UUID> roundRobinUserIds
) {
}
