package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePipelineRequest(
        @NotBlank
        @Size(min = 2, max = 120)
        String name
) {
}
