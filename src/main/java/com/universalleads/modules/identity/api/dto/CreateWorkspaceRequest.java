package com.universalleads.modules.identity.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateWorkspaceRequest(
        @NotBlank @Size(min = 2, max = 160) String name,
        @NotBlank @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,62}$", message = "Use lowercase letters, numbers and hyphens only.") String slug,
        @NotBlank @Size(max = 64) String timezone,
        @NotBlank @Size(max = 16) String locale
) {
}
