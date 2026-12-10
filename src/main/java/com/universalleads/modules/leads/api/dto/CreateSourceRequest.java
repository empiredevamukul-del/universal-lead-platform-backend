package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateSourceRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 50) String icon
) {
}
