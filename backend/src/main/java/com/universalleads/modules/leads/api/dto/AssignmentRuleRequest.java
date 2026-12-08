package com.universalleads.modules.leads.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record AssignmentRuleRequest(
        @NotBlank @Size(max = 120) String name,
        @Min(1) Integer priority,
        Boolean defaultRule,
        Boolean active,
        UUID sourceId,
        UUID campaignId,
        Boolean requireCheckedIn,
        Boolean withinWorkingHours,
        @Min(0) Integer maxUntouched,
        Boolean skipOnLeave,
        @Pattern(regexp = "^(UNASSIGNED|MANAGER)$") String fallbackMode,
        UUID fallbackUserId,
        @Valid List<MemberInput> members
) {
    public record MemberInput(
            UUID userId,
            @Min(1) @Max(10) Integer weight
    ) {
    }
}
