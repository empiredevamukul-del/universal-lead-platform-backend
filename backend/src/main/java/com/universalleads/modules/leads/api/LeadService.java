package com.universalleads.modules.leads.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.leads.api.dto.AssignLeadRequest;
import com.universalleads.modules.leads.api.dto.ChangeStageRequest;
import com.universalleads.modules.leads.api.dto.CreateLeadRequest;
import com.universalleads.modules.leads.api.dto.LeadActivityResponse;
import com.universalleads.modules.leads.api.dto.LeadDetailResponse;
import com.universalleads.modules.leads.api.dto.LeadResponse;
import com.universalleads.modules.leads.api.dto.UpdateLeadRequest;

import java.util.List;
import java.util.UUID;

public interface LeadService {

    PagedResponse<LeadResponse> list(LeadQuery query);

    LeadDetailResponse get(UUID leadId);

    List<LeadActivityResponse> activities(UUID leadId);

    LeadResponse create(CreateLeadRequest request);

    LeadResponse update(UUID leadId, UpdateLeadRequest request);

    LeadResponse changeStage(UUID leadId, ChangeStageRequest request);

    LeadResponse assign(UUID leadId, AssignLeadRequest request);

    void delete(UUID leadId);
}
