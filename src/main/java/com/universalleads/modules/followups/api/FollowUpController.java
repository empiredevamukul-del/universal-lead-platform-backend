package com.universalleads.modules.followups.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.AssignFollowUpRequest;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.CreateFollowUpRequest;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.FollowUpCountsResponse;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.FollowUpResponse;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.RescheduleFollowUpRequest;
import com.universalleads.modules.followups.api.dto.FollowUpDtos.UpdateFollowUpRequest;
import com.universalleads.modules.followups.application.FollowUpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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

@Tag(name = "Follow-ups", description = "Tenant-scoped lead follow-ups derived from lead scheduling plus explicit follow-up records.")
@RestController
@RequestMapping("/api/v1/follow-ups")
@SecurityRequirement(name = "sessionCookie")
public class FollowUpController {

    private final FollowUpService followUpService;

    public FollowUpController(FollowUpService followUpService) {
        this.followUpService = followUpService;
    }

    @Operation(summary = "List follow-ups with search, status/type/assignee/date filters and pagination.")
    @GetMapping
    public PagedResponse<FollowUpResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) List<UUID> assigneeIds,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateTo
    ) {
        return followUpService.list(page, size, search, status, type, assigneeIds, dateFrom, dateTo);
    }

    @Operation(summary = "Total/Pending/Done/Missed counts for the current filters (status ignored).")
    @GetMapping("/counts")
    public FollowUpCountsResponse counts(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) List<UUID> assigneeIds,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateTo
    ) {
        return followUpService.counts(search, type, assigneeIds, dateFrom, dateTo);
    }

    @Operation(summary = "Create a follow-up for a lead.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FollowUpResponse create(@Valid @RequestBody CreateFollowUpRequest request) {
        return followUpService.create(request);
    }

    @Operation(summary = "Mark a follow-up done; clears the lead's Up next card when it was current.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{followUpId}/complete")
    public FollowUpResponse complete(@PathVariable UUID followUpId) {
        return followUpService.complete(followUpId);
    }

    @Operation(summary = "Reschedule a follow-up to a new date/time.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{followUpId}/reschedule")
    public FollowUpResponse reschedule(@PathVariable UUID followUpId,
                                       @Valid @RequestBody RescheduleFollowUpRequest request) {
        return followUpService.reschedule(followUpId, request);
    }

    @Operation(summary = "Reassign a follow-up to another workspace member.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{followUpId}/assign")
    public FollowUpResponse assign(@PathVariable UUID followUpId,
                                   @Valid @RequestBody AssignFollowUpRequest request) {
        return followUpService.assign(followUpId, request);
    }

    @Operation(summary = "Edit follow-up subject, type, schedule and note.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{followUpId}")
    public FollowUpResponse update(@PathVariable UUID followUpId,
                                   @Valid @RequestBody UpdateFollowUpRequest request) {
        return followUpService.update(followUpId, request);
    }
}
