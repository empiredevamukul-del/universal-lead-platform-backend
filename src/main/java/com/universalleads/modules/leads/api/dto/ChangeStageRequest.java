package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ChangeStageRequest(@NotNull UUID stageId) {
}
