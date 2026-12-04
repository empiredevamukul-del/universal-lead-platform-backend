package com.universalleads.modules.authorization.application;

import com.universalleads.common.error.AppException;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.authorization.api.Permission;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuthorizationServiceImpl implements AuthorizationService {

    private final MembershipLookup membershipLookup;

    public AuthorizationServiceImpl(MembershipLookup membershipLookup) {
        this.membershipLookup = membershipLookup;
    }

    @Override
    public boolean hasPermission(UUID userId, UUID tenantId, Permission permission) {
        if (userId == null || tenantId == null || permission == null) {
            return false;
        }
        return membershipLookup.activeRole(userId, tenantId)
                .map(role -> RolePermissions.forRole(role).contains(permission))
                .orElse(false);
    }

    @Override
    public void requirePermission(UUID userId, UUID tenantId, Permission permission) {
        if (!hasPermission(userId, tenantId, permission)) {
            throw AppException.forbidden("FORBIDDEN", "You do not have permission to perform this action.");
        }
    }
}
