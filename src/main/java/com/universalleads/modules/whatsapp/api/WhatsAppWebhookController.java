package com.universalleads.modules.whatsapp.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.universalleads.modules.whatsapp.application.WhatsAppIngestService;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppSettingsRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Public Meta webhook endpoint. Paste https://&lt;public-url&gt;/api/whatsapp/webhook
 * into the Meta app webhook configuration. GET handles the verification
 * handshake; POST ingests messages and delivery statuses.
 */
@Tag(name = "WhatsApp Webhook", description = "Public Meta webhook (no login).")
@RestController
@RequestMapping("/api/whatsapp/webhook")
public class WhatsAppWebhookController {

    private final WhatsAppSettingsRepository settingsRepository;
    private final WhatsAppIngestService ingestService;

    public WhatsAppWebhookController(WhatsAppSettingsRepository settingsRepository,
                                     WhatsAppIngestService ingestService) {
        this.settingsRepository = settingsRepository;
        this.ingestService = ingestService;
    }

    @Operation(summary = "Meta verification handshake.")
    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> verify(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String challenge
    ) {
        if ("subscribe".equals(mode) && token != null && !token.isBlank()
                && settingsRepository.findByWebhookVerifyToken(token).isPresent()) {
            return ResponseEntity.ok(challenge == null ? "" : challenge);
        }
        return ResponseEntity.status(403).body("Forbidden");
    }

    @Operation(summary = "Incoming messages and delivery status updates from Meta.")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> receive(@RequestBody(required = false) JsonNode payload) {
        if (payload == null) {
            return ResponseEntity.ok("ok");
        }
        try {
            var entries = payload.path("entry");
            if (entries.isArray()) {
                for (JsonNode entry : entries) {
                    var changes = entry.path("changes");
                    if (!changes.isArray()) continue;
                    for (JsonNode change : changes) {
                        JsonNode value = change.path("value");
                        String phoneNumberId = value.path("metadata").path("phone_number_id").asText(null);
                        UUID tenantId = resolveTenant(phoneNumberId);
                        if (tenantId == null) continue;
                        ingestStatuses(tenantId, value);
                        ingestMessages(tenantId, value);
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Always ACK so Meta does not retry-storm; failures are visible in logs/run records.
        }
        return ResponseEntity.ok("ok");
    }

    private UUID resolveTenant(String phoneNumberId) {
        if (phoneNumberId == null || phoneNumberId.isBlank()) {
            return null;
        }
        return settingsRepository.findByPhoneNumberId(phoneNumberId)
                .map(s -> s.getTenantId()).orElse(null);
    }

    private void ingestStatuses(UUID tenantId, JsonNode value) {
        var statuses = value.path("statuses");
        if (!statuses.isArray()) return;
        for (JsonNode status : statuses) {
            String waId = status.path("id").asText(null);
            String raw = status.path("status").asText(null);
            ingestService.updateMessageStatus(tenantId, waId, raw);
        }
    }

    private void ingestMessages(UUID tenantId, JsonNode value) {
        var contacts = value.path("contacts");
        String displayName = contacts.isArray() && contacts.size() > 0
                ? contacts.get(0).path("profile").path("name").asText(null) : null;
        var messages = value.path("messages");
        if (!messages.isArray()) return;
        for (JsonNode message : messages) {
            String from = message.path("from").asText(null);
            String type = message.path("type").asText("text");
            String waId = message.path("id").asText(null);
            String text = "";
            String mediaUrl = null;
            String mediaName = null;
            String mediaType = "TEXT";
            switch (type) {
                case "text" -> text = message.path("text").path("body").asText("");
                case "image" -> {
                    mediaType = "IMAGE";
                    mediaUrl = message.path("image").path("id").asText(null);
                    text = message.path("image").path("caption").asText("");
                }
                case "document" -> {
                    mediaType = "DOCUMENT";
                    mediaUrl = message.path("document").path("id").asText(null);
                    mediaName = message.path("document").path("filename").asText(null);
                    text = message.path("document").path("caption").asText("");
                }
                case "audio" -> {
                    mediaType = "AUDIO";
                    mediaUrl = message.path("audio").path("id").asText(null);
                }
                default -> text = "";
            }
            ingestService.ingestIncoming(tenantId, from, displayName, text, mediaType, mediaUrl, mediaName, waId, null);
        }
    }
}
