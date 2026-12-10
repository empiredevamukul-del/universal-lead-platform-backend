package com.universalleads.modules.leads.api.dto;

import java.util.UUID;

public record TestAssignmentRequest(UUID sourceId, UUID campaignId) {
}
