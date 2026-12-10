package com.universalleads.modules.leads.api;

import com.universalleads.modules.leads.api.dto.IntegrationResponse;
import com.universalleads.modules.leads.api.dto.RotateSecretResponse;
import com.universalleads.modules.leads.application.LeadIntegrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Integrations", description = "Platform connections and webhook URLs (Admin only).")
@RestController
@RequestMapping("/api/v1/integrations")
@SecurityRequirement(name = "sessionCookie")
public class IntegrationController {

    private final LeadIntegrationService service;

    public IntegrationController(LeadIntegrationService service) {
        this.service = service;
    }

    @Operation(summary = "List provider integrations with webhook URL, status and last lead received.")
    @GetMapping
    public List<IntegrationResponse> list() {
        return service.listIntegrations();
    }

    @Operation(summary = "Generate or rotate the webhook secret for a provider. The raw secret is returned once.")
    @SecurityRequirement(name = "csrfToken")
    @PostMapping("/{provider}/rotate-secret")
    public RotateSecretResponse rotateSecret(@PathVariable String provider) {
        return service.rotateSecret(provider);
    }
}
