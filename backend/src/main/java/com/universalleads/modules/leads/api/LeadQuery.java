package com.universalleads.modules.leads.api;

import java.util.UUID;

public record LeadQuery(
        int page,
        int size,
        String search,
        UUID stageId,
        UUID ownerId,
        boolean unassigned
) {
}
