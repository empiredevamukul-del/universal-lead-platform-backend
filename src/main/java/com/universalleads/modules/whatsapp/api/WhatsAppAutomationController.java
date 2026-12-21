package com.universalleads.modules.whatsapp.api;

import com.universalleads.common.api.PagedResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.AutomationResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.AutomationRunResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.ToggleAutomationRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.UpsertAutomationRequest;
import com.universalleads.modules.whatsapp.application.WhatsAppService;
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

@Tag(name = "WhatsApp Automations", description = "Trigger/condition/action automations with run logs.")
@RestController
@RequestMapping("/api/v1/whatsapp/automations")
@SecurityRequirement(name = "sessionCookie")
public class WhatsAppAutomationController {

    private final WhatsAppService whatsAppService;

    public WhatsAppAutomationController(WhatsAppService whatsAppService) {
        this.whatsAppService = whatsAppService;
    }

    @Operation(summary = "List automations.")
    @GetMapping
    public List<AutomationResponse> list() {
        return whatsAppService.listAutomations();
    }

    @Operation(summary = "Create an automation.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AutomationResponse create(@Valid @RequestBody UpsertAutomationRequest request) {
        return whatsAppService.createAutomation(request);
    }

    @Operation(summary = "Edit an automation.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{automationId}")
    public AutomationResponse update(@PathVariable UUID automationId,
                                     @Valid @RequestBody UpsertAutomationRequest request) {
        return whatsAppService.updateAutomation(automationId, request);
    }

    @Operation(summary = "Activate/deactivate an automation.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{automationId}/active")
    public AutomationResponse setActive(@PathVariable UUID automationId,
                                        @Valid @RequestBody ToggleAutomationRequest request) {
        return whatsAppService.setAutomationActive(automationId, request.active());
    }

    @Operation(summary = "Duplicate an automation (copy starts switched off).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{automationId}/duplicate")
    public AutomationResponse duplicate(@PathVariable UUID automationId) {
        return whatsAppService.duplicateAutomation(automationId);
    }

    @Operation(summary = "Delete an automation.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/{automationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID automationId) {
        whatsAppService.deleteAutomation(automationId);
    }

    @Operation(summary = "Recent automation run logs.")
    @GetMapping("/runs")
    public PagedResponse<AutomationRunResponse> runs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return whatsAppService.listRuns(page, size);
    }
}
