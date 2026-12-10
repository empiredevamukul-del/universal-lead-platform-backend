package com.universalleads.modules.identity.api.dto;

import jakarta.validation.constraints.Pattern;

public record UpdateMemberRequest(
        @Pattern(regexp = "^(ADMIN|MANAGER|EMPLOYEE|INACTIVE)$", message = "Unsupported role or status update.") String action,
        Boolean onLeave,
        Boolean checkedIn
) {
    public UpdateMemberRequest(String action) {
        this(action, null, null);
    }
}
