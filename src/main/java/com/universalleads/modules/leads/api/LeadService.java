package com.universalleads.modules.leads.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.leads.api.dto.AddNoteRequest;
import com.universalleads.modules.leads.api.dto.AssignLeadRequest;
import com.universalleads.modules.leads.api.dto.BulkActionResponse;
import com.universalleads.modules.leads.api.dto.BulkAssignRequest;
import com.universalleads.modules.leads.api.dto.BulkDeleteRequest;
import com.universalleads.modules.leads.api.dto.BulkFollowupRequest;
import com.universalleads.modules.leads.api.dto.BulkStatusRequest;
import com.universalleads.modules.leads.api.dto.ChangeStageRequest;
import com.universalleads.modules.leads.api.dto.CreateLeadRequest;
import com.universalleads.modules.leads.api.dto.LeadActivityResponse;
import com.universalleads.modules.leads.api.dto.LeadCountsResponse;
import com.universalleads.modules.leads.api.dto.LeadDetailResponse;
import com.universalleads.modules.leads.api.dto.LeadResponse;
import com.universalleads.modules.leads.api.dto.ScheduleFollowupRequest;
import com.universalleads.modules.leads.api.dto.UpdateLeadRequest;

import java.util.List;
import java.util.UUID;

public interface LeadService {

    PagedResponse<LeadResponse> list(LeadQuery query);

    LeadCountsResponse counts(LeadQuery query);

    LeadDetailResponse get(UUID leadId);

    List<LeadActivityResponse> activities(UUID leadId);

    LeadResponse create(CreateLeadRequest request);

    LeadResponse update(UUID leadId, UpdateLeadRequest request);

    LeadResponse changeStage(UUID leadId, ChangeStageRequest request);

    LeadResponse assign(UUID leadId, AssignLeadRequest request);

    LeadResponse scheduleFollowup(UUID leadId, ScheduleFollowupRequest request);

    LeadResponse addNote(UUID leadId, AddNoteRequest request);

    LeadResponse logCall(UUID leadId);

    BulkActionResponse bulkAssign(BulkAssignRequest request);

    BulkActionResponse bulkStatus(BulkStatusRequest request);

    BulkActionResponse bulkFollowup(BulkFollowupRequest request);

    BulkActionResponse bulkDelete(BulkDeleteRequest request);

    void delete(UUID leadId);
}
