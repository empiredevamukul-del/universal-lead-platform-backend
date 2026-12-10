package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record BulkDeleteRequest(@NotEmpty List<UUID> leadIds) {
}
