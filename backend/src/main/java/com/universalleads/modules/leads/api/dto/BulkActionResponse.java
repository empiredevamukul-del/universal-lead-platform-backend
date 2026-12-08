package com.universalleads.modules.leads.api.dto;

public record BulkActionResponse(int requested, int succeeded, int skipped, int failed) {
}
