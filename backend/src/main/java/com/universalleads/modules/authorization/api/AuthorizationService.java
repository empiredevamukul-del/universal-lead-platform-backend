package com.universalleads.modules.authorization.api;

import java.util.UUID;

public interface AuthorizationService {

    boolean hasPermission(UUID userId, UUID tenantId, Permission permission);

    void requirePermission(UUID userId, UUID tenantId, Permission permission);
}
