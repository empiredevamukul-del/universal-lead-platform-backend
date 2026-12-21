package com.universalleads.modules.emailmarketing.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.ChangeEmailStatusRequest;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.EmailContactResponse;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.EmailCountsResponse;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.ImportEmailContactsRequest;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.ImportResult;
import com.universalleads.modules.emailmarketing.api.dto.EmailContactDtos.UpsertEmailContactRequest;
import com.universalleads.modules.emailmarketing.application.EmailMarketingService;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Tag(name = "Email Marketing", description = "Email contacts and subscription statuses, tenant-scoped.")
@RestController
@RequestMapping("/api/v1/email-contacts")
@SecurityRequirement(name = "sessionCookie")
public class EmailMarketingController {

    private final EmailMarketingService service;

    public EmailMarketingController(EmailMarketingService service) {
        this.service = service;
    }

    @Operation(summary = "List email contacts with search/filters and pagination.")
    @GetMapping
    public PagedResponse<EmailContactResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) List<String> statuses,
            @RequestParam(required = false) List<String> lists,
            @RequestParam(required = false) List<String> campaigns,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateTo
    ) {
        return service.list(page, size, search, statuses, lists, campaigns, dateFrom, dateTo);
    }

    @Operation(summary = "Subscribed/unsubscribed/bounced counts.")
    @GetMapping("/counts")
    public EmailCountsResponse counts() {
        return service.counts();
    }

    @Operation(summary = "Distinct list names.")
    @GetMapping("/lists")
    public List<String> lists() {
        return service.listNames();
    }

    @Operation(summary = "Distinct campaign names.")
    @GetMapping("/campaigns")
    public List<String> campaigns() {
        return service.campaignNames();
    }

    @Operation(summary = "Add a contact.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmailContactResponse create(@Valid @RequestBody UpsertEmailContactRequest request) {
        return service.create(request);
    }

    @Operation(summary = "Import contacts (CSV rows parsed by the frontend).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/import")
    public ImportResult importContacts(@Valid @RequestBody ImportEmailContactsRequest request) {
        return service.importContacts(request);
    }

    @Operation(summary = "Edit a contact.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{contactId}")
    public EmailContactResponse update(@PathVariable UUID contactId,
                                       @Valid @RequestBody UpsertEmailContactRequest request) {
        return service.update(contactId, request);
    }

    @Operation(summary = "Change subscription status.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{contactId}/status")
    public EmailContactResponse changeStatus(@PathVariable UUID contactId,
                                             @Valid @RequestBody ChangeEmailStatusRequest request) {
        return service.changeStatus(contactId, request);
    }

    @Operation(summary = "Delete a contact.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID contactId) {
        service.delete(contactId);
    }
}
