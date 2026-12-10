package com.universalleads.modules.leads.api.dto;

import com.universalleads.modules.leads.domain.CampaignEntity;

import java.util.UUID;

public record CampaignResponse(UUID id, UUID sourceId, String sourceName, String name,
                               String externalId, boolean active) {

    public static CampaignResponse from(CampaignEntity campaign, String sourceName) {
        return new CampaignResponse(campaign.getId(), campaign.getSourceId(), sourceName,
                campaign.getName(), campaign.getExternalId(), campaign.isActive());
    }
}
