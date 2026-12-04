package com.universalleads.modules.identity.api.dto;

import java.util.UUID;

public record WorkspaceSummary(
        UUID id,
        String name,
        String slug,
        String role,
        String timezone,
        String locale
) {
}
