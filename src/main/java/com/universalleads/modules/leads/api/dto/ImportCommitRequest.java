package com.universalleads.modules.leads.api.dto;

import java.util.Map;

public record ImportCommitRequest(Map<String, String> duplicateDecisions) {
}
