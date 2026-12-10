package com.universalleads.modules.leads.api.dto;

import java.util.UUID;

public record WebhookIngestResponse(String status, UUID leadId, String message) {
}
