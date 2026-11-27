package com.universalleads.common.security;

import java.security.Principal;
import java.util.UUID;

public record CurrentPrincipal(
        UUID userId,
        String email,
        UUID sessionId,
        UUID activeTenantId
) implements Principal {
    @Override
    public String getName() {
        return userId.toString();
    }
}
