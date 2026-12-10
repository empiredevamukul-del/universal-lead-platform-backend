package com.universalleads.modules.leads.api.dto;

import java.util.UUID;

public record ImportCommitResponse(UUID batchId, int imported, int updated, int skipped, int failed) {
}
