package com.universalleads.modules.leads.api.dto;

import java.util.List;

public record LeadDetailResponse(
        LeadResponse lead,
        String pipelineName,
        String stageName,
        List<LeadActivityResponse> activities,
        String sourceName,
        String campaignName
) {
    public LeadDetailResponse(LeadResponse lead, String pipelineName, String stageName,
                              List<LeadActivityResponse> activities) {
        this(lead, pipelineName, stageName, activities, null, null);
    }
}
