package com.universalleads.common.security;

import com.universalleads.common.error.AppException;

import java.util.UUID;

public final class TenantContext {

    private static final ThreadLocal<UUID> ACTIVE_TENANT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(UUID tenantId) {
        if (tenantId == null) {
            ACTIVE_TENANT.remove();
        } else {
            ACTIVE_TENANT.set(tenantId);
        }
    }

    public static UUID get() {
        return ACTIVE_TENANT.get();
    }

    public static UUID require() {
        UUID tenantId = ACTIVE_TENANT.get();
        if (tenantId == null) {
            throw AppException.badRequest("WORKSPACE_REQUIRED", "Select a workspace before performing this action.");
        }
        return tenantId;
    }

    public static void clear() {
        ACTIVE_TENANT.remove();
    }
}
