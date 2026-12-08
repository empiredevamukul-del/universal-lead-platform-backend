package com.universalleads.modules.leads.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CorrelationContext;
import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.authorization.api.MembershipLookup;
import com.universalleads.modules.leads.api.dto.WebhookIngestResponse;
import com.universalleads.modules.leads.domain.CampaignEntity;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.domain.LeadIntegrationEntity;
import com.universalleads.modules.leads.domain.LeadSourceEntity;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.leads.domain.WebhookEventEntity;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import com.universalleads.modules.leads.infrastructure.WebhookEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Common lead-capture pipeline for every platform (BRD Section 4.2):
 * store raw payload, normalise, validate, de-dupe, resolve source/campaign,
 * round-robin assign, activity-log. Platform-specific payload shapes for
 * Meta Lead Ads and WhatsApp are unwrapped; the remaining providers post
 * flat field names which are mapped generically.
 */
@Service
public class WebhookIngestionService {

    private static final Logger log = LoggerFactory.getLogger(WebhookIngestionService.class);

    private record Extracted(String name, String email, String phone, String company,
                             String campaignName, String externalRef, String externalCampaignId,
                             Map<String, Object> formAnswers) {
    }

    private final WebhookEventRepository webhookEventRepository;
    private final LeadRepository leadRepository;
    private final LeadActivityRepository activityRepository;
    private final PipelineRepository pipelineRepository;
    private final PipelineStageRepository stageRepository;
    private final MembershipLookup membershipLookup;
    private final AuditService auditService;
    private final AssignmentService assignmentService;
    private final SourceCampaignService sourceCampaignService;
    private final LeadIntegrationService integrationService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public WebhookIngestionService(WebhookEventRepository webhookEventRepository,
                                   LeadRepository leadRepository,
                                   LeadActivityRepository activityRepository,
                                   PipelineRepository pipelineRepository,
                                   PipelineStageRepository stageRepository,
                                   MembershipLookup membershipLookup,
                                   AuditService auditService,
                                   AssignmentService assignmentService,
                                   SourceCampaignService sourceCampaignService,
                                   LeadIntegrationService integrationService,
                                   ObjectMapper objectMapper,
                                   Clock clock) {
        this.webhookEventRepository = webhookEventRepository;
        this.leadRepository = leadRepository;
        this.activityRepository = activityRepository;
        this.pipelineRepository = pipelineRepository;
        this.stageRepository = stageRepository;
        this.membershipLookup = membershipLookup;
        this.auditService = auditService;
        this.assignmentService = assignmentService;
        this.sourceCampaignService = sourceCampaignService;
        this.integrationService = integrationService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public WebhookIngestResponse process(String providerRaw, UUID tenantId, String rawSecret,
                                         Map<String, Object> body) {
        String provider = LeadIntegrationService.normalizeProvider(providerRaw);
        if (tenantId == null) {
            throw AppException.badRequest("TENANT_REQUIRED", "tenantId query parameter is required.");
        }
        LeadIntegrationEntity integration = integrationService.findIntegration(tenantId, provider)
                .orElseThrow(() -> AppException.forbidden("INTEGRATION_NOT_CONFIGURED",
                        "Connect this provider from the Integrations screen (generate a webhook secret) before sending leads."));
        if (!integrationService.verifySecret(integration, rawSecret)) {
            throw AppException.forbidden("WEBHOOK_SECRET_INVALID", "Invalid webhook secret.");
        }
        Map<String, Object> safeBody = body == null ? Map.of() : body;
        Extracted extracted = extract(provider, safeBody);
        Instant now = clock.instant();
        integrationService.touchReceived(integration);

        if (extracted.externalRef() != null) {
            var existingEvent = webhookEventRepository
                    .findByTenantIdAndProviderAndExternalRef(tenantId, provider, extracted.externalRef());
            if (existingEvent.isPresent()) {
                WebhookEventEntity event = existingEvent.get();
                log.info("Duplicate webhook for {} lead {} ignored (idempotent retry)", provider, extracted.externalRef());
                return new WebhookIngestResponse("DUPLICATE", event.getLeadId(),
                        "Already processed; no new lead created.");
            }
        }

        String rawPayload = serialize(safeBody);
        WebhookEventEntity event = webhookEventRepository.save(new WebhookEventEntity(
                UUID.randomUUID(), tenantId, provider, extracted.externalRef(), rawPayload,
                "RECEIVED", null, null, now));

        String phone = extracted.phone() == null ? null
                : PhoneNormalizer.normalize(extracted.phone()).orElse(null);
        String email = extracted.email() == null ? null : PhoneNormalizer.normalizeEmail(extracted.email());
        if (email != null && !PhoneNormalizer.isValidEmail(email)) {
            email = null;
        }
        if (phone == null && email == null) {
            String error = "Lead has neither a valid phone number nor a valid email address.";
            event.resolve("FAILED", null, error);
            webhookEventRepository.save(event);
            UUID systemActor = workspaceActor(tenantId);
            if (systemActor != null) {
                auditService.record(tenantId, systemActor, "WEBHOOK_LEAD_FAILED", "WEBHOOK_EVENT", event.getId(),
                        null, Map.of("provider", provider, "error", error), correlationOrNull());
            }
            return new WebhookIngestResponse("FAILED", null, error + " Stored as a failed webhook event for review.");
        }

        LeadSourceEntity source = sourceCampaignService.getOrCreateSource(
                tenantId, LeadIntegrationService.sourceNameFor(provider));

        var duplicate = findDuplicate(tenantId, phone, email);
        if (duplicate.isPresent()) {
            LeadEntity existing = duplicate.get();
            event.resolve("DUPLICATE", existing.getId(), null);
            webhookEventRepository.save(event);
            existing.touchActivity(now);
            leadRepository.save(existing);
            String message = "Enquired again from " + source.getName();
            Map<String, Object> after = new HashMap<>(existing.snapshot());
            after.put("message", message);
            activityRepository.save(new LeadActivityEntity(
                    UUID.randomUUID(), tenantId, existing.getId(), workspaceActor(tenantId),
                    "LEAD_ENQUIRY_AGAIN", Map.of(), after, message, correlationOrNull(), now));
            return new WebhookIngestResponse("DUPLICATE", existing.getId(),
                    "Existing lead updated with a new enquiry from " + source.getName() + ".");
        }

        UUID systemActor = workspaceActor(tenantId);
        if (systemActor == null) {
            event.resolve("FAILED", null, "Workspace has no active member to own captured leads.");
            webhookEventRepository.save(event);
            return new WebhookIngestResponse("FAILED", null, "Workspace has no active member.");
        }

        PipelineEntity pipeline = pipelineRepository.findByTenantIdOrderByCreatedAtAsc(tenantId).stream()
                .filter(p -> "ACTIVE".equals(p.getStatus()))
                .findFirst()
                .orElseThrow(() -> AppException.unprocessable("NO_PIPELINE", "Create a pipeline before capturing leads."));
        PipelineStageEntity firstStage = stageRepository
                .findByTenantIdAndPipelineIdOrderByPositionAsc(tenantId, pipeline.getId()).stream()
                .findFirst()
                .orElseThrow(() -> AppException.unprocessable("NO_STAGE", "The default pipeline has no stage."));

        UUID campaignId = null;
        if (extracted.campaignName() != null) {
            CampaignEntity campaign = sourceCampaignService.getOrCreateCampaign(
                    tenantId, source.getId(), extracted.campaignName(), extracted.externalCampaignId());
            campaignId = campaign == null ? null : campaign.getId();
        }

        String name = extracted.name() == null || extracted.name().isBlank()
                ? "Lead from " + source.getName()
                : extracted.name().trim();
        if (name.length() > 150) {
            name = name.substring(0, 150);
        }
        LeadEntity lead = new LeadEntity(
                UUID.randomUUID(), tenantId, pipeline.getId(), firstStage.getId(), null, name,
                phone, email, null, null, "INR", null, "ACTIVE", systemActor, now, now, null);
        Object pageUrl = extracted.formAnswers().get("pageUrl");
        lead.updateBranding(extracted.company(), source.getId(), campaignId, "MEDIUM",
                pageUrl == null ? null : String.valueOf(pageUrl), null, now);
        lead.setImportContext(null, extracted.externalRef(), extracted.formAnswers());
        leadRepository.save(lead);
        assignmentService.tryAssign(tenantId, lead, systemActor);

        String message = "Lead created from " + source.getName()
                + (extracted.externalRef() == null ? "" : ": ID " + extracted.externalRef());
        Map<String, Object> after = new HashMap<>(lead.snapshot());
        after.put("message", message);
        activityRepository.save(new LeadActivityEntity(
                UUID.randomUUID(), tenantId, lead.getId(), systemActor, "LEAD_CREATED",
                Map.of(), after, message, correlationOrNull(), now));

        event.resolve("CREATED", lead.getId(), null);
        webhookEventRepository.save(event);
        return new WebhookIngestResponse("CREATED", lead.getId(), message);
    }

    private java.util.Optional<LeadEntity> findDuplicate(UUID tenantId, String phone, String email) {
        if (phone != null) {
            var byPhone = leadRepository.findByTenantIdAndStatusAndPhone(tenantId, "ACTIVE", phone);
            if (byPhone.isPresent()) {
                return byPhone;
            }
        }
        if (email != null) {
            return leadRepository.findByTenantIdAndStatusAndEmailIgnoreCase(tenantId, "ACTIVE", email);
        }
        return java.util.Optional.empty();
    }

    private UUID workspaceActor(UUID tenantId) {
        List<MembershipLookup.MemberInfo> members = membershipLookup.activeMembers(tenantId);
        if (members == null || members.isEmpty()) {
            return null;
        }
        return members.stream()
                .filter(member -> "OWNER".equals(member.role()))
                .map(MembershipLookup.MemberInfo::userId)
                .findFirst()
                .orElse(members.get(0).userId());
    }

    private String serialize(Map<String, Object> body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private Extracted extract(String provider, Map<String, Object> body) {
        return switch (provider) {
            case "meta" -> extractMeta(body);
            case "whatsapp" -> extractWhatsApp(body);
            default -> extractFlat(provider, body);
        };
    }

    private Extracted extractMeta(Map<String, Object> body) {
        Map<String, Object> value = firstLeadgenValue(body);
        Map<String, Object> form = new LinkedHashMap<>();
        String externalRef = firstString(value, "leadgen_id", "leadgenId", "id");
        if (externalRef == null) {
            externalRef = firstString(body, "externalRef", "externalId", "leadId", "id");
        }
        putIfPresent(form, "adId", firstString(value, "ad_id"));
        putIfPresent(form, "adsetId", firstString(value, "adset_id"));
        putIfPresent(form, "formId", firstString(value, "form_id"));
        putIfPresent(form, "campaignId", firstString(value, "campaign_id"));
        // Meta webhooks carry only IDs; contact fields arrive when the sender
        // enriches the payload via the Graph API. Flat fields are still honoured.
        return new Extracted(
                firstString(body, "name", "fullName", "full_name"),
                firstString(body, "email", "emailAddress"),
                firstString(body, "phone", "mobile", "phoneNumber"),
                firstString(body, "company", "companyName"),
                firstString(body, "campaign", "campaignName", "campaign_name"),
                externalRef,
                firstString(value, "campaign_id"),
                form);
    }

    private Extracted extractWhatsApp(Map<String, Object> body) {
        Map<String, Object> value = firstChangeValue(body);
        Map<String, Object> form = new LinkedHashMap<>();
        String phone = null;
        String externalRef = null;
        String messageText = null;
        Object messages = value == null ? null : value.get("messages");
        if (messages instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> raw) {
            Map<String, Object> message = castMap(raw);
            phone = firstString(message, "from");
            externalRef = firstString(message, "id");
            Object textObj = message.get("text");
            if (textObj instanceof Map<?, ?> textRaw) {
                messageText = firstString(castMap(textRaw), "body");
            }
            if (messageText == null) {
                messageText = firstString(message, "body");
            }
        }
        String profileName = null;
        Object contacts = value == null ? null : value.get("contacts");
        if (contacts instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> raw) {
            Map<String, Object> contact = castMap(raw);
            Object profile = contact.get("profile");
            if (profile instanceof Map<?, ?> profileRaw) {
                profileName = firstString(castMap(profileRaw), "name");
            }
            if (phone == null) {
                phone = firstString(contact, "wa_id");
            }
        }
        Object metadata = value == null ? null : value.get("metadata");
        if (metadata instanceof Map<?, ?> metaRaw) {
            putIfPresent(form, "receivingNumber", firstString(castMap(metaRaw), "display_phone_number"));
        }
        putIfPresent(form, "firstMessage", messageText);
        return new Extracted(
                profileName != null ? profileName : firstString(body, "name", "fullName", "profileName"),
                firstString(body, "email"),
                phone != null ? phone : firstString(body, "phone", "mobile", "from", "number"),
                firstString(body, "company"),
                firstString(body, "campaign", "campaignName"),
                externalRef != null ? externalRef : firstString(body, "externalRef", "externalId", "id"),
                firstString(body, "campaignId", "campaign_id"),
                form);
    }

    private Extracted extractFlat(String provider, Map<String, Object> body) {
        Map<String, Object> form = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : body.entrySet()) {
            Object value = entry.getValue();
            if (value != null && !(value instanceof Map) && !(value instanceof List)
                    && form.size() < 50) {
                form.put(entry.getKey(), String.valueOf(value));
            }
        }
        String externalRef = firstString(body,
                "externalRef", "externalId", "leadId", "lead_id", "queryId", "query_id", "id");
        return new Extracted(
                firstString(body, "name", "fullName", "full_name", "profileName", "buyerName", "buyer_name"),
                firstString(body, "email", "emailAddress", "email_address"),
                firstString(body, "phone", "mobile", "mobileNumber", "mobile_number", "phoneNumber",
                        "number", "from", "whatsappNumber"),
                firstString(body, "company", "companyName", "company_name"),
                firstString(body, "campaign", "campaignName", "campaign_name"),
                externalRef,
                firstString(body, "campaignId", "campaign_id"),
                form);
    }

    private Map<String, Object> firstChangeValue(Map<String, Object> body) {
        Object entry = body.get("entry");
        if (entry instanceof List<?> entries && !entries.isEmpty()
                && entries.get(0) instanceof Map<?, ?> entryRaw) {
            Object changes = castMap(entryRaw).get("changes");
            if (changes instanceof List<?> list && !list.isEmpty()
                    && list.get(0) instanceof Map<?, ?> changeRaw) {
                Object value = castMap(changeRaw).get("value");
                if (value instanceof Map<?, ?> valueRaw) {
                    return castMap(valueRaw);
                }
            }
        }
        return body;
    }

    private Map<String, Object> firstLeadgenValue(Map<String, Object> body) {
        Map<String, Object> value = firstChangeValue(body);
        return value == body ? body : value;
    }

    private Map<String, Object> castMap(Map<?, ?> raw) {
        Map<String, Object> result = new LinkedHashMap<>();
        raw.forEach((key, val) -> result.put(String.valueOf(key), val));
        return result;
    }

    private String firstString(Map<String, Object> map, String... keys) {
        if (map == null) {
            return null;
        }
        for (String key : keys) {
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(key) && entry.getValue() != null) {
                    String value = String.valueOf(entry.getValue()).trim();
                    if (!value.isEmpty() && !"null".equalsIgnoreCase(value)) {
                        return value;
                    }
                }
            }
        }
        return null;
    }

    private void putIfPresent(Map<String, Object> map, String key, String value) {
        if (value != null && !value.isBlank()) {
            map.put(key, value);
        }
    }

    private UUID correlationOrNull() {
        try {
            return UUID.fromString(CorrelationContext.get());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
