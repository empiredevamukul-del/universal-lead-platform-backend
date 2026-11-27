package com.universalleads.modules.authorization.api;

import java.util.Optional;
import java.util.UUID;

public interface MembershipLookup {

    Optional<String> activeRole(UUID userId, UUID tenantId);
}
