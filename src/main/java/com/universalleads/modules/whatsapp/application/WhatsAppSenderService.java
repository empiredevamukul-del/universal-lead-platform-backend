package com.universalleads.modules.whatsapp.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.universalleads.modules.whatsapp.domain.WhatsAppSettingsEntity;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Sends WhatsApp messages. Sandbox mode (no Meta credentials saved for the tenant)
 * simulates delivery locally; live mode calls the WhatsApp Business Cloud API.
 * Add provider integrations here behind this single entry point.
 */
@Service
public class WhatsAppSenderService {

    private static final String GRAPH_BASE = "https://graph.facebook.com/v21.0";

    private final WhatsAppSettingsRepository settingsRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public WhatsAppSenderService(WhatsAppSettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    public record SendResult(boolean ok, String waMessageId, String status, String error) {
    }

    @Transactional(readOnly = true)
    public Optional<WhatsAppSettingsEntity> settingsForTenant(UUID tenantId) {
        return settingsRepository.findByTenantId(tenantId);
    }

    public boolean isSandbox(UUID tenantId) {
        return settingsRepository.findByTenantId(tenantId)
                .map(WhatsAppSettingsEntity::isSandbox)
                .orElse(true);
    }

    public SendResult sendText(UUID tenantId, String toPhone, String body) {
        Optional<WhatsAppSettingsEntity> settings = settingsRepository.findByTenantId(tenantId);
        if (settings.isEmpty() || settings.get().isSandbox()) {
            return new SendResult(true, "sandbox-" + UUID.randomUUID(), "DELIVERED", null);
        }
        Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "to", digitsOnly(toPhone),
                "type", "text",
                "text", Map.of("body", body == null ? "" : body));
        return postMessage(settings.get(), payload);
    }

    public SendResult sendTemplate(UUID tenantId, String toPhone, String templateName, String language,
                                   List<String> parameters) {
        Optional<WhatsAppSettingsEntity> settings = settingsRepository.findByTenantId(tenantId);
        if (settings.isEmpty() || settings.get().isSandbox()) {
            return new SendResult(true, "sandbox-" + UUID.randomUUID(), "DELIVERED", null);
        }
        var components = List.of(Map.of(
                "type", "body",
                "parameters", (parameters == null ? List.<Map<String, Object>>of() : parameters.stream()
                        .map(value -> Map.<String, Object>of("type", "text", "text", value == null ? "" : value))
                        .toList())));
        Map<String, Object> payload = Map.of(
                "messaging_product", "whatsapp",
                "to", digitsOnly(toPhone),
                "type", "template",
                "template", Map.of(
                        "name", templateName,
                        "language", Map.of("code", language == null || language.isBlank() ? "en" : language),
                        "components", components));
        return postMessage(settings.get(), payload);
    }

    /** Live-mode probe used by Settings "Test connection" and template sync. */
    public SendResult testConnection(UUID tenantId) {
        Optional<WhatsAppSettingsEntity> settings = settingsRepository.findByTenantId(tenantId);
        if (settings.isEmpty() || settings.get().isSandbox()) {
            return new SendResult(true, null, "SANDBOX", "Sandbox mode: no Meta credentials saved, sending is simulated.");
        }
        WhatsAppSettingsEntity entity = settings.get();
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GRAPH_BASE + "/" + entity.getPhoneNumberId() + "?fields=display_phone_number,verified_name"))
                    .header("Authorization", "Bearer " + entity.getAccessToken())
                    .GET()
                    .timeout(Duration.ofSeconds(15))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return new SendResult(true, null, "OK", "Connected to Meta WhatsApp Cloud API.");
            }
            return new SendResult(false, null, "FAILED", "Meta returned HTTP " + response.statusCode() + ": " + truncate(response.body()));
        } catch (Exception ex) {
            return new SendResult(false, null, "FAILED", "Could not reach Meta: " + truncate(ex.getMessage()));
        }
    }

    /** Fetch live template status from Meta; empty when sandbox/unavailable. */
    public Optional<String> fetchTemplateStatus(UUID tenantId, String templateName) {
        Optional<WhatsAppSettingsEntity> settings = settingsRepository.findByTenantId(tenantId);
        if (settings.isEmpty() || settings.get().isSandbox() || settings.get().getWabaId() == null) {
            return Optional.empty();
        }
        WhatsAppSettingsEntity entity = settings.get();
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GRAPH_BASE + "/" + entity.getWabaId()
                            + "/message_templates?name=" + templateName + "&fields=name,status"))
                    .header("Authorization", "Bearer " + entity.getAccessToken())
                    .GET()
                    .timeout(Duration.ofSeconds(15))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                var root = objectMapper.readTree(response.body());
                var data = root.path("data");
                if (data.isArray() && data.size() > 0) {
                    return Optional.ofNullable(data.get(0).path("status").asText(null));
                }
            }
        } catch (Exception ignored) {
            // Sync is best-effort; caller surfaces sandbox treatment.
        }
        return Optional.empty();
    }

    private SendResult postMessage(WhatsAppSettingsEntity settings, Map<String, Object> payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GRAPH_BASE + "/" + settings.getPhoneNumberId() + "/messages"))
                    .header("Authorization", "Bearer " + settings.getAccessToken())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .timeout(Duration.ofSeconds(20))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                var root = objectMapper.readTree(response.body());
                String waId = root.path("messages").path(0).path("id").asText(null);
                return new SendResult(true, waId, "SENT", null);
            }
            return new SendResult(false, null, "FAILED", "Meta returned HTTP " + response.statusCode() + ": " + truncate(response.body()));
        } catch (Exception ex) {
            return new SendResult(false, null, "FAILED", "Could not reach Meta: " + truncate(ex.getMessage()));
        }
    }

    static String digitsOnly(String phone) {
        return phone == null ? "" : phone.replaceAll("\\D", "");
    }

    private static String truncate(String value) {
        if (value == null) return "";
        return value.length() > 300 ? value.substring(0, 300) : value;
    }
}
