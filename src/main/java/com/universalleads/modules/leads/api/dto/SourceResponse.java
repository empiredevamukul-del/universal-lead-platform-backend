package com.universalleads.modules.leads.api.dto;

import com.universalleads.modules.leads.domain.LeadSourceEntity;

import java.util.UUID;

public record SourceResponse(UUID id, String name, String icon, boolean active, boolean system) {

    public static SourceResponse from(LeadSourceEntity source) {
        return new SourceResponse(source.getId(), source.getName(), source.getIcon(),
                source.isActive(), source.isSystem());
    }
}
