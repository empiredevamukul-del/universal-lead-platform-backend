package com.universalleads.modules.leads.api.dto;

import java.time.Instant;
import java.util.UUID;

public record ExportJobResponse(UUID id, String status, int rowCount, Instant createdAt, String error) {
}
