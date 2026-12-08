package com.universalleads.modules.leads.api.dto;

import java.util.UUID;

public record TestAssignmentResponse(UUID ruleId, String ruleName, UUID assigneeUserId,
                                     String assigneeName, String reason) {
}
