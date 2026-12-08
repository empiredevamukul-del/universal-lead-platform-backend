package com.universalleads.modules.leads.api.dto;

import java.time.Instant;
import java.util.UUID;

public record IntegrationResponse(
        String provider,
        String sourceName,
        UUID sourceId,
        String webhookUrl,
        boolean connected,
        Instant lastReceivedAt,
        String lastStatus
) {
}
