package com.universalleads.modules.leads.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.List;
import java.util.UUID;

public record ImportAssignRequest(
        @NotBlank @Pattern(regexp = "^(ROUND_ROBIN|SINGLE|FILE_COLUMN|UNASSIGNED)$") String mode,
        List<UUID> employeeIds
) {
}
