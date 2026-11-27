package com.universalleads.common.security;

import com.universalleads.common.error.AppException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CurrentContext {

    public CurrentPrincipal requirePrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CurrentPrincipal principal)) {
            throw AppException.unauthorized("AUTHENTICATION_REQUIRED", "Authentication is required.");
        }
        return principal;
    }

    public UUID requireUserId() {
        return requirePrincipal().userId();
    }

    public UUID requireActiveTenantId() {
        UUID tenantId = requirePrincipal().activeTenantId();
        if (tenantId == null) {
            throw AppException.badRequest("WORKSPACE_REQUIRED", "Select a workspace before performing this action.");
        }
        return tenantId;
    }
}
