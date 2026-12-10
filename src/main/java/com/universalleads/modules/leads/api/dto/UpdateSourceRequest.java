package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.Size;

public record UpdateSourceRequest(
        @Size(min = 1, max = 100) String name,
        @Size(max = 50) String icon,
        Boolean active
) {
}
