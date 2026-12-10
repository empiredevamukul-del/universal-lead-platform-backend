package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ChangeStageRequest(
        @NotNull UUID stageId,
        @Size(max = 500) String lostReason
) {
    public ChangeStageRequest(UUID stageId) {
        this(stageId, null);
    }
}
