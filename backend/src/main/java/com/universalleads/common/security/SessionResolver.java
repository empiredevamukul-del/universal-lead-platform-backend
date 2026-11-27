package com.universalleads.common.security;

import java.util.UUID;

public interface SessionResolver {

    ResolvedSession resolve(String rawToken);

    record ResolvedSession(
            UUID userId,
            String email,
            UUID sessionId,
            UUID activeTenantId
    ) {
    }
}
