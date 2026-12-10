package com.universalleads.modules.leads.api;

import com.universalleads.modules.leads.api.dto.CreateSourceRequest;
import com.universalleads.modules.leads.api.dto.SourceResponse;
import com.universalleads.modules.leads.api.dto.UpdateSourceRequest;
import com.universalleads.modules.leads.application.SourceCampaignService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Lead Sources", description = "Tenant-managed lead source master list.")
@RestController
@RequestMapping("/api/v1/lead-sources")
@SecurityRequirement(name = "sessionCookie")
public class LeadSourceController {

    private final SourceCampaignService service;

    public LeadSourceController(SourceCampaignService service) {
        this.service = service;
    }

    @Operation(summary = "List lead sources in the active workspace.")
    @GetMapping
    public List<SourceResponse> list() {
        return service.listSources();
    }

    @Operation(summary = "Create a lead source (Admin only).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SourceResponse create(@Valid @RequestBody CreateSourceRequest request) {
        return service.createSource(request);
    }

    @Operation(summary = "Rename, set icon, or activate/deactivate a lead source (Admin only).")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{sourceId}")
    public SourceResponse update(@PathVariable UUID sourceId, @Valid @RequestBody UpdateSourceRequest request) {
        return service.updateSource(sourceId, request);
    }
}
