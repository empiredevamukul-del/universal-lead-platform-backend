package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateCampaignRequest(
        @NotNull UUID sourceId,
        @NotBlank @Size(max = 300) String name,
        @Size(max = 200) String externalId
) {
}
