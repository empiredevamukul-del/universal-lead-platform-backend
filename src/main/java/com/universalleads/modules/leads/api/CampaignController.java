package com.universalleads.modules.leads.api;

import com.universalleads.modules.leads.api.dto.CampaignResponse;
import com.universalleads.modules.leads.api.dto.CreateCampaignRequest;
import com.universalleads.modules.leads.application.SourceCampaignService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Campaigns", description = "Campaigns captured per lead source.")
@RestController
@RequestMapping("/api/v1/campaigns")
@SecurityRequirement(name = "sessionCookie")
public class CampaignController {

    private final SourceCampaignService service;

    public CampaignController(SourceCampaignService service) {
        this.service = service;
    }

    @Operation(summary = "List campaigns, optionally filtered by source.")
    @GetMapping
    public List<CampaignResponse> list(@RequestParam(required = false) UUID sourceId) {
        return service.listCampaigns(sourceId);
    }

    @Operation(summary = "Create a campaign under a source (Admin only).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignResponse create(@Valid @RequestBody CreateCampaignRequest request) {
        return service.createCampaign(request);
    }
}
