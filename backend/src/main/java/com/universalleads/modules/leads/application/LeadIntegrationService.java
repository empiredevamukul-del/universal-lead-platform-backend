package com.universalleads.modules.leads.application;

import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.leads.api.dto.IntegrationResponse;
import com.universalleads.modules.leads.api.dto.RotateSecretResponse;
import com.universalleads.modules.leads.domain.LeadIntegrationEntity;
import com.universalleads.modules.leads.domain.LeadSourceEntity;
import com.universalleads.modules.leads.infrastructure.LeadIntegrationRepository;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import com.universalleads.modules.leads.infrastructure.WebhookEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Integration rows per provider (BRD Section 4). The Admin generates a webhook
 * secret per provider from the Integrations screen; platform callbacks must
 * present it, and only its SHA-256 hash is stored.
 */
@Service
public class LeadIntegrationService {

    public record ProviderInfo(String provider, String sourceName) {
    }

    public static final List<ProviderInfo> PROVIDERS = List.of(
            new ProviderInfo("meta", "Facebook Ads"),
            new ProviderInfo("whatsapp", "WhatsApp"),
            new ProviderInfo("google", "Google Ads"),
            new ProviderInfo("linkedin", "LinkedIn"),
            new ProviderInfo("website", "Website"),
            new ProviderInfo("indiamart", "IndiaMART")
    );

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private final LeadIntegrationRepository integrationRepository;
    private final LeadSourceRepository sourceRepository;
    private final WebhookEventRepository webhookEventRepository;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final AuditService auditService;
    private final Clock clock;
    private final String baseUrl;

    public LeadIntegrationService(LeadIntegrationRepository integrationRepository,
                                  LeadSourceRepository sourceRepository,
                                  WebhookEventRepository webhookEventRepository,
                                  AuthorizationService authorizationService,
                                  CurrentContext currentContext,
                                  AuditService auditService,
                                  Clock clock,
                                  @Value("${app.base-url:http://localhost:5173}") String baseUrl) {
        this.integrationRepository = integrationRepository;
        this.sourceRepository = sourceRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.auditService = auditService;
        this.clock = clock;
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public List<IntegrationResponse> listIntegrations() {
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        Map<String, LeadIntegrationEntity> rows = integrationRepository.findByTenantIdOrderByProviderAsc(tenantId).stream()
                .collect(java.util.stream.Collectors.toMap(LeadIntegrationEntity::getProvider, row -> row, (a, b) -> a));
        return PROVIDERS.stream().map(provider -> {
            LeadIntegrationEntity row = rows.get(provider.provider());
            String lastStatus = webhookEventRepository
                    .findFirstByTenantIdAndProviderOrderByCreatedAtDesc(tenantId, provider.provider())
                    .map(event -> event.getStatus())
                    .orElse(null);
            return new IntegrationResponse(provider.provider(), provider.sourceName(),
                    row == null ? null : row.getSourceId(),
                    webhookUrl(provider.provider(), tenantId),
                    row != null && row.getSecretHash() != null,
                    row == null ? null : row.getLastReceivedAt(),
                    lastStatus);
        }).toList();
    }

    @Transactional
    public RotateSecretResponse rotateSecret(String provider) {
        String normalized = normalizeProvider(provider);
        UUID tenantId = requirePermission(Permission.PIPELINE_CONFIGURE);
        UUID actorId = currentContext.requireUserId();
        String sourceName = sourceNameFor(normalized);
        LeadSourceEntity source = sourceRepository.findByTenantIdAndNameIgnoreCase(tenantId, sourceName).orElse(null);
        String rawSecret = generateSecret();
        var now = clock.instant();
        LeadIntegrationEntity row = integrationRepository.findByTenantIdAndProvider(tenantId, normalized)
                .orElseGet(() -> new LeadIntegrationEntity(UUID.randomUUID(), tenantId, normalized,
                        source == null ? null : source.getId(), null, null, actorId, now, now));
        row.rotateSecret(hash(rawSecret), source == null ? null : source.getId(), actorId, now);
        integrationRepository.save(row);
        auditService.record(tenantId, actorId, "INTEGRATION_SECRET_ROTATED", "LEAD_INTEGRATION", row.getId(),
                null, Map.of("provider", normalized), null);
        return new RotateSecretResponse(normalized, rawSecret, webhookUrl(normalized, tenantId));
    }

    public Optional<LeadIntegrationEntity> findIntegration(UUID tenantId, String provider) {
        return integrationRepository.findByTenantIdAndProvider(tenantId, normalizeProvider(provider));
    }

    public boolean verifySecret(LeadIntegrationEntity integration, String rawSecret) {
        if (integration == null || rawSecret == null || rawSecret.isBlank()
                || integration.getSecretHash() == null) {
            return false;
        }
        return MessageDigest.isEqual(
                integration.getSecretHash().getBytes(StandardCharsets.UTF_8),
                hash(rawSecret.trim()).getBytes(StandardCharsets.UTF_8));
    }

    public void touchReceived(LeadIntegrationEntity integration) {
        integration.touchReceived(clock.instant());
        integrationRepository.save(integration);
    }

    public String webhookUrl(String provider, UUID tenantId) {
        return baseUrl + "/api/v1/webhooks/" + provider + "?tenantId=" + tenantId;
    }

    public static String normalizeProvider(String provider) {
        if (provider == null) {
            throw AppException.badRequest("UNKNOWN_PROVIDER", "Unknown integration provider.");
        }
        String normalized = provider.trim().toLowerCase(java.util.Locale.ROOT);
        if (PROVIDERS.stream().noneMatch(p -> p.provider().equals(normalized))) {
            throw AppException.badRequest("UNKNOWN_PROVIDER",
                    "Unsupported provider '" + provider + "'. Supported: meta, whatsapp, google, linkedin, website, indiamart.");
        }
        return normalized;
    }

    public static String sourceNameFor(String provider) {
        return PROVIDERS.stream()
                .filter(p -> p.provider().equals(provider))
                .map(ProviderInfo::sourceName)
                .findFirst()
                .orElseThrow(() -> AppException.badRequest("UNKNOWN_PROVIDER", "Unknown integration provider."));
    }

    static String generateSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HEX.formatHex(bytes);
    }

    static String hash(String rawValue) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HEX.formatHex(digest.digest(rawValue.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable.", ex);
        }
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }
}
