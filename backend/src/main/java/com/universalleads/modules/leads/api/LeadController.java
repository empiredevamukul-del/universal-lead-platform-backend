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
import com.universalleads.modules.leads.api.dto.DuplicateLeadResponse;
import com.universalleads.modules.leads.api.dto.LeadActivityResponse;
import com.universalleads.modules.leads.api.dto.LeadCountsResponse;
import com.universalleads.modules.leads.api.dto.LeadDetailResponse;
import com.universalleads.modules.leads.api.dto.LeadResponse;
import com.universalleads.modules.leads.api.dto.ScheduleFollowupRequest;
import com.universalleads.modules.leads.api.dto.UpdateLeadRequest;
import com.universalleads.modules.leads.application.DuplicateLeadException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Tag(name = "Leads", description = "Tenant-scoped lead lifecycle in the active workspace (BRD All Leads).")
@RestController
@RequestMapping("/api/v1/leads")
@SecurityRequirement(name = "sessionCookie")
public class LeadController {

    private final LeadService leadService;

    public LeadController(LeadService leadService) {
        this.leadService = leadService;
    }

    @Operation(summary = "Search leads with server-side search, filters, tabs and pagination.")
    @GetMapping
    public PagedResponse<LeadResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID stageId,
            @RequestParam(required = false) List<UUID> stageIds,
            @RequestParam(required = false) List<UUID> sourceIds,
            @RequestParam(required = false) List<UUID> campaignIds,
            @RequestParam(required = false) List<UUID> assigneeIds,
            @RequestParam(required = false) UUID ownerId,
            @RequestParam(defaultValue = "false") boolean includeUnassigned,
            @RequestParam(defaultValue = "false") boolean unassigned,
            @RequestParam(required = false) String tab,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateTo,
            @RequestParam(required = false) UUID importBatchId,
            @RequestParam(required = false) String sort
    ) {
        return leadService.list(buildQuery(page, size, search, stageId, stageIds, sourceIds, campaignIds,
                assigneeIds, ownerId, includeUnassigned, unassigned, tab, dateFrom, dateTo, importBatchId, sort));
    }

    @Operation(summary = "Unassigned and Untouched badge counts for the current filters.")
    @GetMapping("/counts")
    public LeadCountsResponse counts(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) List<UUID> stageIds,
            @RequestParam(required = false) List<UUID> sourceIds,
            @RequestParam(required = false) List<UUID> campaignIds,
            @RequestParam(required = false) List<UUID> assigneeIds,
            @RequestParam(defaultValue = "false") boolean includeUnassigned,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateTo
    ) {
        return leadService.counts(new LeadQuery(0, 1, search, stageIds, sourceIds, campaignIds,
                assigneeIds, includeUnassigned, "all", dateFrom, dateTo, null, "createdDesc"));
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

    @Operation(summary = "Create a lead. Returns 409 DUPLICATE_LEAD when phone/email already exists and forceCreate is not set.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    public ResponseEntity<?> create(@Valid @RequestBody CreateLeadRequest request) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(leadService.create(request));
        } catch (DuplicateLeadException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new DuplicateLeadResponse(
                    "DUPLICATE_LEAD", ex.getMessage(), ex.getExistingLeadId(),
                    ex.getExistingLeadName(), ex.getExistingOwnerId()));
        }
    }

    @Operation(summary = "Update lead details. Omitted fields keep their current values.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{leadId}")
    public LeadResponse update(@PathVariable UUID leadId, @Valid @RequestBody UpdateLeadRequest request) {
        return leadService.update(leadId, request);
    }

    @Operation(summary = "Change lead status (stage). Moving to Lost requires a reason; Converted leads are read-only.")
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

    @Operation(summary = "Alias used by the BRD API sketch: POST assign.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{leadId}/assign")
    public LeadResponse assignPost(@PathVariable UUID leadId, @Valid @RequestBody AssignLeadRequest request) {
        return leadService.assign(leadId, request);
    }

    @Operation(summary = "Schedule a follow-up for a lead.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{leadId}/followups")
    public LeadResponse scheduleFollowup(@PathVariable UUID leadId,
                                         @Valid @RequestBody ScheduleFollowupRequest request) {
        return leadService.scheduleFollowup(leadId, request);
    }

    @Operation(summary = "Add a note to the lead timeline.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{leadId}/notes")
    public LeadResponse addNote(@PathVariable UUID leadId, @Valid @RequestBody AddNoteRequest request) {
        return leadService.addNote(leadId, request);
    }

    @Operation(summary = "Log a call on the lead timeline.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{leadId}/call")
    public LeadResponse logCall(@PathVariable UUID leadId) {
        return leadService.logCall(leadId);
    }

    @Operation(summary = "Bulk assign selected leads to one employee or round-robin among selected employees.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/bulk/assign")
    public BulkActionResponse bulkAssign(@Valid @RequestBody BulkAssignRequest request) {
        return leadService.bulkAssign(request);
    }

    @Operation(summary = "Bulk change status of selected leads.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/bulk/status")
    public BulkActionResponse bulkStatus(@Valid @RequestBody BulkStatusRequest request) {
        return leadService.bulkStatus(request);
    }

    @Operation(summary = "Bulk schedule follow-ups for selected leads.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/bulk/followup")
    public BulkActionResponse bulkFollowup(@Valid @RequestBody BulkFollowupRequest request) {
        return leadService.bulkFollowup(request);
    }

    @Operation(summary = "Bulk soft-delete selected leads (Admin only).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/bulk/delete")
    public BulkActionResponse bulkDelete(@Valid @RequestBody BulkDeleteRequest request) {
        return leadService.bulkDelete(request);
    }

    @Operation(summary = "Soft-delete a lead. The record and activity history remain for audit.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/{leadId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID leadId) {
        leadService.delete(leadId);
    }

    private LeadQuery buildQuery(int page, int size, String search, UUID stageId, List<UUID> stageIds,
                                 List<UUID> sourceIds, List<UUID> campaignIds, List<UUID> assigneeIds,
                                 UUID ownerId, boolean includeUnassigned, boolean unassigned, String tab,
                                 Instant dateFrom, Instant dateTo, UUID importBatchId, String sort) {
        List<UUID> mergedStages = stageIds != null && !stageIds.isEmpty() ? stageIds
                : stageId == null ? List.of() : List.of(stageId);
        List<UUID> mergedAssignees = assigneeIds != null && !assigneeIds.isEmpty() ? assigneeIds
                : ownerId == null ? List.of() : List.of(ownerId);
        boolean includeUnassignedOwner = includeUnassigned || unassigned;
        String resolvedTab = tab == null || tab.isBlank() ? (unassigned ? "unassigned" : "all") : tab;
        return new LeadQuery(page, size, search, mergedStages, sourceIds, campaignIds,
                mergedAssignees, includeUnassignedOwner, resolvedTab, dateFrom, dateTo, importBatchId,
                sort == null || sort.isBlank() ? "createdDesc" : sort);
    }
}
