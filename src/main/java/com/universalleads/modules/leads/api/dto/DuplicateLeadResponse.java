package com.universalleads.modules.leads.api.dto;

import java.util.UUID;

public record DuplicateLeadResponse(
        String code,
        String message,
        UUID existingLeadId,
        String existingLeadName,
        UUID existingOwnerId
) {
}
