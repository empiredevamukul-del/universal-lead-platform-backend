package com.universalleads.modules.leads.application;

import com.universalleads.common.error.AppException;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.leads.domain.LeadEntity;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class LeadAccessPolicy {

    private final MembershipLookup membershipLookup;

    public LeadAccessPolicy(MembershipLookup membershipLookup) {
        this.membershipLookup = membershipLookup;
    }

    public void requireVisible(UUID userId, UUID tenantId, LeadEntity lead) {
        if (isEmployee(userId, tenantId) && !userId.equals(lead.getOwnerId())) {
            throw AppException.forbidden("LEAD_ACCESS_DENIED", "Employees can access only leads assigned to them.");
        }
    }

    public UUID restrictOwnerFilter(UUID userId, UUID tenantId, UUID requestedOwnerId, boolean unassigned) {
        if (!isEmployee(userId, tenantId)) {
            return requestedOwnerId;
        }
        if (unassigned) {
            throw AppException.forbidden("LEAD_ACCESS_DENIED", "Employees can access only leads assigned to them.");
        }
        if (requestedOwnerId != null && !requestedOwnerId.equals(userId)) {
            throw AppException.forbidden("LEAD_ACCESS_DENIED", "Employees can filter only leads assigned to them.");
        }
        return userId;
    }

    private boolean isEmployee(UUID userId, UUID tenantId) {
        return "EMPLOYEE".equals(membershipLookup.activeRole(userId, tenantId).orElse(null));
    }
}
