package com.universalleads.modules.capartners.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.CaCommissionResponse;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.CaPartnerCountsResponse;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.CaPartnerResponse;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.ReferredLeadResponse;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.UpsertCaCommissionRequest;
import com.universalleads.modules.capartners.api.dto.CaPartnerDtos.UpsertCaPartnerRequest;
import com.universalleads.modules.capartners.application.CaPartnerService;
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

@Tag(name = "CA Partners", description = "Chartered Accountant referral partners and their commissions (manual amounts).")
@RestController
@RequestMapping("/api/v1/ca-partners")
@SecurityRequirement(name = "sessionCookie")
public class CaPartnerController {

    private final CaPartnerService caPartnerService;

    public CaPartnerController(CaPartnerService caPartnerService) {
        this.caPartnerService = caPartnerService;
    }

    @Operation(summary = "List CA partners with search/city/status filters.")
    @GetMapping
    public PagedResponse<CaPartnerResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String status
    ) {
        return caPartnerService.list(page, size, search, city, status);
    }

    @Operation(summary = "Partner counts by status.")
    @GetMapping("/counts")
    public CaPartnerCountsResponse counts() {
        return caPartnerService.counts();
    }

    @Operation(summary = "Distinct partner cities.")
    @GetMapping("/cities")
    public List<String> cities() {
        return caPartnerService.cities();
    }

    @Operation(summary = "Get one partner with referral/commission totals.")
    @GetMapping("/{partnerId}")
    public CaPartnerResponse get(@PathVariable UUID partnerId) {
        return caPartnerService.get(partnerId);
    }

    @Operation(summary = "Add a partner.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CaPartnerResponse create(@Valid @RequestBody UpsertCaPartnerRequest request) {
        return caPartnerService.create(request);
    }

    @Operation(summary = "Edit a partner.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{partnerId}")
    public CaPartnerResponse update(@PathVariable UUID partnerId,
                                    @Valid @RequestBody UpsertCaPartnerRequest request) {
        return caPartnerService.update(partnerId, request);
    }

    @Operation(summary = "Leads referred by this partner.")
    @GetMapping("/{partnerId}/leads")
    public List<ReferredLeadResponse> referredLeads(@PathVariable UUID partnerId) {
        return caPartnerService.referredLeads(partnerId);
    }

    @Operation(summary = "Commission entries for a partner.")
    @GetMapping("/{partnerId}/commissions")
    public List<CaCommissionResponse> commissions(@PathVariable UUID partnerId) {
        return caPartnerService.commissions(partnerId);
    }

    @Operation(summary = "Add a commission entry (manual amount).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{partnerId}/commissions")
    @ResponseStatus(HttpStatus.CREATED)
    public CaCommissionResponse createCommission(@PathVariable UUID partnerId,
                                                 @Valid @RequestBody UpsertCaCommissionRequest request) {
        return caPartnerService.createCommission(partnerId, request);
    }

    @Operation(summary = "Edit a commission entry.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/commissions/{commissionId}")
    public CaCommissionResponse updateCommission(@PathVariable UUID commissionId,
                                                 @Valid @RequestBody UpsertCaCommissionRequest request) {
        return caPartnerService.updateCommission(commissionId, request);
    }

    @Operation(summary = "Delete a commission entry.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/commissions/{commissionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCommission(@PathVariable UUID commissionId) {
        caPartnerService.deleteCommission(commissionId);
    }
}
