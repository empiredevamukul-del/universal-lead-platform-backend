package com.universalleads.modules.marketing.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.MarketingEntryResponse;
import com.universalleads.modules.marketing.api.dto.MarketingDtos.UpsertMarketingEntryRequest;
import com.universalleads.modules.marketing.application.MarketingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Tag(name = "Performance Marketing", description = "Daily spend reporting per ad channel (manual entry; API sync TODO in MarketingService).")
@RestController
@RequestMapping("/api/v1/performance-marketing")
@SecurityRequirement(name = "sessionCookie")
public class PerformanceMarketingController {

    private final MarketingService marketingService;

    public PerformanceMarketingController(MarketingService marketingService) {
        this.marketingService = marketingService;
    }

    @Operation(summary = "List entries for a channel (META, LINKEDIN, GOOGLE_ADS).")
    @GetMapping("/entries")
    public PagedResponse<MarketingEntryResponse> list(
            @RequestParam String channel,
            @RequestParam(required = false) String campaign,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        return marketingService.listEntries(channel, campaign, dateFrom, dateTo, page, size);
    }

    @Operation(summary = "Distinct campaign names for a channel (filter suggestions).")
    @GetMapping("/campaigns")
    public List<String> campaigns(@RequestParam String channel) {
        return marketingService.listCampaigns(channel);
    }

    @Operation(summary = "Add a daily entry.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public MarketingEntryResponse create(@RequestParam String channel,
                                         @Valid @RequestBody UpsertMarketingEntryRequest request) {
        return marketingService.createEntry(channel, request);
    }

    @Operation(summary = "Edit a daily entry.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/entries/{entryId}")
    public MarketingEntryResponse update(@PathVariable UUID entryId,
                                         @Valid @RequestBody UpsertMarketingEntryRequest request) {
        return marketingService.updateEntry(entryId, request);
    }

    @Operation(summary = "Delete a daily entry.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/entries/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID entryId) {
        marketingService.deleteEntry(entryId);
    }
}
