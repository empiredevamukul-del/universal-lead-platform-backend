package com.universalleads.modules.leads.api.dto;

import java.util.List;
import java.util.UUID;

public record AssignmentRuleResponse(
        UUID id,
        String name,
        int priority,
        boolean defaultRule,
        boolean active,
        UUID sourceId,
        String sourceName,
        UUID campaignId,
        String campaignName,
        boolean requireCheckedIn,
        boolean withinWorkingHours,
        Integer maxUntouched,
        boolean skipOnLeave,
        String fallbackMode,
        UUID fallbackUserId,
        String fallbackUserName,
        UUID lastUserId,
        List<Member> members
) {
    public record Member(UUID userId, String userName, int position, int weight, boolean active) {
    }
}
