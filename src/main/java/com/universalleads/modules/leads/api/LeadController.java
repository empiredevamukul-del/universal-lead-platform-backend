package com.universalleads.modules.leads.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.leads.api.dto.AssignLeadRequest;
import com.universalleads.modules.leads.api.dto.ChangeStageRequest;
import com.universalleads.modules.leads.api.dto.CreateLeadRequest;
import com.universalleads.modules.leads.api.dto.LeadActivityResponse;
import com.universalleads.modules.leads.api.dto.LeadDetailResponse;
import com.universalleads.modules.leads.api.dto.LeadResponse;
import com.universalleads.modules.leads.api.dto.UpdateLeadRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Leads", description = "Tenant-scoped lead lifecycle in the active workspace.")
@RestController
@RequestMapping("/api/v1/leads")
@SecurityRequirement(name = "sessionCookie")
public class LeadController {

    private final LeadService leadService;

    public LeadController(LeadService leadService) {
        this.leadService = leadService;
    }

    @Operation(summary = "Search active leads with server-side filtering and pagination.")
    @GetMapping
    public PagedResponse<LeadResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID stageId,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(defaultValue = "false") boolean unassigned
    ) {
        return leadService.list(new LeadQuery(page, size, search, stageId, ownerId, unassigned));
    }

    @Operation(summary = "Get a lead with its pipeline, stage and activity history.")
    @GetMapping("/{leadId}")
    public LeadDetailResponse get(@PathVariable UUID leadId) {
        return leadService.get(leadId);
    }

    @Operation(summary = "List activity history for a lead.")
    @GetMapping("/{leadId}/activities")
    public List<LeadActivityResponse> activities(@PathVariable UUID leadId) {
        return leadService.activities(leadId);
    }

    @Operation(summary = "Create a lead in a pipeline stage of the active workspace.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeadResponse create(@Valid @RequestBody CreateLeadRequest request) {
        return leadService.create(request);
    }

    @Operation(summary = "Update lead details. Omitted fields keep their current values.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{leadId}")
    public LeadResponse update(@PathVariable UUID leadId, @Valid @RequestBody UpdateLeadRequest request) {
        return leadService.update(leadId, request);
    }

    @Operation(summary = "Move a lead to another stage of the same pipeline.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{leadId}/stage")
    public LeadResponse changeStage(@PathVariable UUID leadId, @Valid @RequestBody ChangeStageRequest request) {
        return leadService.changeStage(leadId, request);
    }

    @Operation(summary = "Assign or unassign a lead owner.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{leadId}/assign")
    public LeadResponse assign(@PathVariable UUID leadId, @Valid @RequestBody AssignLeadRequest request) {
        return leadService.assign(leadId, request);
    }

    @Operation(summary = "Soft-delete a lead. The record and activity history remain for audit.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/{leadId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID leadId) {
        leadService.delete(leadId);
    }
}
