package com.universalleads.modules.leads.api;

import com.universalleads.modules.leads.api.dto.WebhookIngestResponse;
import com.universalleads.modules.leads.application.LeadIntegrationService;
import com.universalleads.modules.leads.application.WebhookIngestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@Tag(name = "Webhooks", description = "Public lead-capture webhooks from Meta, WhatsApp, Google, LinkedIn, website and IndiaMART.")
@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

    private final WebhookIngestionService ingestionService;
    private final LeadIntegrationService integrationService;

    public WebhookController(WebhookIngestionService ingestionService,
                             LeadIntegrationService integrationService) {
        this.ingestionService = ingestionService;
        this.integrationService = integrationService;
    }

    @Operation(summary = "Receive a lead from a connected platform. Requires tenantId and the X-Webhook-Secret header.")
    @PostMapping("/{provider}")
    public ResponseEntity<WebhookIngestResponse> receive(
            @PathVariable String provider,
            @RequestParam(required = false) UUID tenantId,
            @RequestHeader(value = "X-Webhook-Secret", required = false) String secret,
            @RequestBody(required = false) Map<String, Object> body) {
        WebhookIngestResponse response = ingestionService.process(provider, tenantId, secret, body);
        int status = "CREATED".equals(response.status()) ? 201 : 200;
        return ResponseEntity.status(status).body(response);
    }

    @Operation(summary = "Meta webhook verification handshake (hub.mode / hub.challenge).")
    @GetMapping(value = "/{provider}", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verify(
            @PathVariable String provider,
            @RequestParam(required = false) UUID tenantId,
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.challenge", required = false) String challenge,
            @RequestParam(name = "hub.verify_token", required = false) String verifyToken) {
        if (tenantId == null || challenge == null || !"subscribe".equals(mode)) {
            return ResponseEntity.status(403).body("Forbidden");
        }
        var integration = integrationService.findIntegration(tenantId, provider).orElse(null);
        if (integration == null || !integrationService.verifySecret(integration, verifyToken)) {
            return ResponseEntity.status(403).body("Forbidden");
        }
        return ResponseEntity.ok(challenge);
    }
}
