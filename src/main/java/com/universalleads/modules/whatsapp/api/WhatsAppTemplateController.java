package com.universalleads.modules.whatsapp.api;

import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.TemplateResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.UpsertTemplateRequest;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "WhatsApp Templates", description = "Message templates. Live sending requires Meta approval; sandbox treats all as approved.")
@RestController
@RequestMapping("/api/v1/whatsapp/templates")
@SecurityRequirement(name = "sessionCookie")
public class WhatsAppTemplateController {

    private final WhatsAppService whatsAppService;

    public WhatsAppTemplateController(WhatsAppService whatsAppService) {
        this.whatsAppService = whatsAppService;
    }

    @Operation(summary = "List templates.")
    @GetMapping
    public List<TemplateResponse> list() {
        return whatsAppService.listTemplates();
    }

    @Operation(summary = "Create a template.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TemplateResponse create(@Valid @RequestBody UpsertTemplateRequest request) {
        return whatsAppService.createTemplate(request);
    }

    @Operation(summary = "Edit a template.")
    @SecurityRequirement(name = "csrfToken")
    @PatchMapping("/{templateId}")
    public TemplateResponse update(@PathVariable UUID templateId,
                                   @Valid @RequestBody UpsertTemplateRequest request) {
        return whatsAppService.updateTemplate(templateId, request);
    }

    @Operation(summary = "Delete a template.")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/{templateId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID templateId) {
        whatsAppService.deleteTemplate(templateId);
    }

    @Operation(summary = "Sync approval status from Meta (sandbox: marks Approved).")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{templateId}/sync")
    public TemplateResponse sync(@PathVariable UUID templateId) {
        return whatsAppService.syncTemplate(templateId);
    }
}
