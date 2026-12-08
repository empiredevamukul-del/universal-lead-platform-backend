package com.universalleads.modules.leads.api.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ExportLeadsRequest(
        String search,
        List<UUID> stageIds,
        List<UUID> sourceIds,
        List<UUID> campaignIds,
        List<UUID> assigneeIds,
        Boolean includeUnassigned,
        String tab,
        Instant dateFrom,
        Instant dateTo,
        UUID importBatchId,
        List<UUID> leadIds
) {
}
