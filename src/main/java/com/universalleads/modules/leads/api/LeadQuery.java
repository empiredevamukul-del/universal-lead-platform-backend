package com.universalleads.modules.leads.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LeadQuery(
        int page,
        int size,
        String search,
        List<UUID> stageIds,
        List<UUID> sourceIds,
        List<UUID> campaignIds,
        List<UUID> assigneeIds,
        boolean includeUnassignedOwner,
        String tab,
        Instant dateFrom,
        Instant dateTo,
        UUID importBatchId,
        String sort
) {
    public LeadQuery(int page, int size, String search, UUID stageId, UUID ownerId, boolean unassigned) {
        this(page, size, search,
                stageId == null ? List.of() : List.of(stageId),
                List.of(), List.of(),
                !unassigned && ownerId != null ? List.of(ownerId) : List.of(),
                unassigned,
                unassigned ? "unassigned" : "all",
                null, null, null, "createdDesc");
    }
}
