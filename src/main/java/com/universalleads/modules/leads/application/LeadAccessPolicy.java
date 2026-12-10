package com.universalleads.modules.leads.application;

import com.universalleads.common.error.AppException;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.leads.api.LeadQuery;
import com.universalleads.modules.leads.domain.LeadEntity;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class LeadAccessPolicy {

    private final MembershipLookup membershipLookup;

    public LeadAccessPolicy(MembershipLookup membershipLookup) {
        this.membershipLookup = membershipLookup;
    }

    public boolean isEmployee(UUID userId, UUID tenantId) {
        return "EMPLOYEE".equals(membershipLookup.activeRole(userId, tenantId).orElse(null));
    }

    public void requireVisible(UUID userId, UUID tenantId, LeadEntity lead) {
        if (isEmployee(userId, tenantId) && !userId.equals(lead.getOwnerId())) {
            throw AppException.forbidden("LEAD_ACCESS_DENIED", "Employees can access only leads assigned to them.");
        }
    }

    /** Legacy restriction kept for compatibility with older callers/tests. */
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

    /**
     * BRD Section 8: a Sales Executive sees only their own leads, so assignee
     * filters may name only themselves and the Unassigned tab is not available.
     * Tab checks are skipped for the counts endpoint (counts ignore the tab).
     */
    public void requireFilterAllowed(UUID userId, UUID tenantId, LeadQuery query, boolean includeTab) {
        if (!isEmployee(userId, tenantId)) {
            return;
        }
        if (query.includeUnassignedOwner()) {
            throw AppException.forbidden("LEAD_ACCESS_DENIED", "Employees can access only leads assigned to them.");
        }
        if (includeTab && "unassigned".equalsIgnoreCase(query.tab())) {
            throw AppException.forbidden("LEAD_ACCESS_DENIED", "Employees can access only leads assigned to them.");
        }
        List<UUID> assignees = query.assigneeIds() == null ? List.of() : query.assigneeIds();
        for (UUID assignee : assignees) {
            if (!userId.equals(assignee)) {
                throw AppException.forbidden("LEAD_ACCESS_DENIED", "Employees can filter only leads assigned to them.");
            }
        }
    }
}
