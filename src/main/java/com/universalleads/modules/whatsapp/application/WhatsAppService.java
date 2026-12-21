package com.universalleads.modules.whatsapp.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.universalleads.common.api.PagedResponse;
import com.universalleads.common.error.AppException;
import com.universalleads.common.security.CurrentContext;
import com.universalleads.modules.authorization.api.AuthorizationService;
import com.universalleads.modules.authorization.api.Permission;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import com.universalleads.modules.leads.application.LeadAccessPolicy;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.AssignConversationRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.AutomationResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.AutomationRunResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.ConversationResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.CreateLeadResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.QuickReplyResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SaveSettingsRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SendMessageRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SendTemplateRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SettingsResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SimulateRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.SimulateResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.TemplateResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.TestConnectionResponse;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.UpdateTagsRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.UpsertAutomationRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.UpsertQuickReplyRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.UpsertTemplateRequest;
import com.universalleads.modules.whatsapp.api.dto.WhatsAppDtos.WhatsAppMessageResponse;
import com.universalleads.modules.whatsapp.domain.WhatsAppAutomationEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppContactEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppMessageEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppQuickReplyEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppSettingsEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppTemplateEntity;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppAutomationRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppAutomationRunRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppContactRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppMessageRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppQuickReplyRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppSettingsRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppTemplateRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class WhatsAppService {

    private static final Set<String> TRIGGER_TYPES = Set.of(
            "NEW_LEAD_CREATED", "MESSAGE_RECEIVED", "KEYWORD_MATCH", "LEAD_STATUS_CHANGED",
            "FOLLOWUP_CREATED", "FOLLOWUP_MISSED", "NO_REPLY");

    private final WhatsAppSettingsRepository settingsRepository;
    private final WhatsAppContactRepository contactRepository;
    private final WhatsAppMessageRepository messageRepository;
    private final WhatsAppTemplateRepository templateRepository;
    private final WhatsAppAutomationRepository automationRepository;
    private final WhatsAppAutomationRunRepository runRepository;
    private final WhatsAppQuickReplyRepository quickReplyRepository;
    private final MembershipRepository membershipRepository;
    private final UserAccountRepository userRepository;
    private final LeadRepository leadRepository;
    private final LeadActivityRepository activityRepository;
    private final PipelineStageRepository stageRepository;
    private final LeadSourceRepository sourceRepository;
    private final LeadAccessPolicy leadAccessPolicy;
    private final AuthorizationService authorizationService;
    private final CurrentContext currentContext;
    private final WhatsAppSenderService senderService;
    private final WhatsAppIngestService ingestService;
    private final Clock clock;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public WhatsAppService(WhatsAppSettingsRepository settingsRepository,
                           WhatsAppContactRepository contactRepository,
                           WhatsAppMessageRepository messageRepository,
                           WhatsAppTemplateRepository templateRepository,
                           WhatsAppAutomationRepository automationRepository,
                           WhatsAppAutomationRunRepository runRepository,
                           WhatsAppQuickReplyRepository quickReplyRepository,
                           MembershipRepository membershipRepository,
                           UserAccountRepository userRepository,
                           LeadRepository leadRepository,
                           LeadActivityRepository activityRepository,
                           PipelineStageRepository stageRepository,
                           LeadSourceRepository sourceRepository,
                           LeadAccessPolicy leadAccessPolicy,
                           AuthorizationService authorizationService,
                           CurrentContext currentContext,
                           WhatsAppSenderService senderService,
                           WhatsAppIngestService ingestService,
                           Clock clock) {
        this.settingsRepository = settingsRepository;
        this.contactRepository = contactRepository;
        this.messageRepository = messageRepository;
        this.templateRepository = templateRepository;
        this.automationRepository = automationRepository;
        this.runRepository = runRepository;
        this.quickReplyRepository = quickReplyRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.leadRepository = leadRepository;
        this.activityRepository = activityRepository;
        this.stageRepository = stageRepository;
        this.sourceRepository = sourceRepository;
        this.leadAccessPolicy = leadAccessPolicy;
        this.authorizationService = authorizationService;
        this.currentContext = currentContext;
        this.senderService = senderService;
        this.ingestService = ingestService;
        this.clock = clock;
    }

    // ---- Settings ----

    @Transactional(readOnly = true)
    public SettingsResponse getSettings() {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        return settingsRepository.findByTenantId(tenantId)
                .map(WhatsAppService::toSettingsResponse)
                .orElseGet(() -> new SettingsResponse(null, null, false, null, false, true, "/api/whatsapp/webhook"));
    }

    @Transactional
    public SettingsResponse saveSettings(SaveSettingsRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        Instant now = clock.instant();
        WhatsAppSettingsEntity settings = settingsRepository.findByTenantId(tenantId)
                .orElseGet(() -> new WhatsAppSettingsEntity(UUID.randomUUID(), tenantId, null, null, null, null, now, now));
        settings.update(request.phoneNumberId(), request.wabaId(), request.accessToken(),
                request.webhookVerifyToken(), now);
        settingsRepository.save(settings);
        return toSettingsResponse(settings);
    }

    @Transactional(readOnly = true)
    public TestConnectionResponse testConnection() {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        var result = senderService.testConnection(tenantId);
        return new TestConnectionResponse("SANDBOX".equals(result.status()), result.ok(),
                result.error() == null ? "Connected." : result.error());
    }

    // ---- Conversations & messages ----

    @Transactional(readOnly = true)
    public PagedResponse<ConversationResponse> listConversations(int page, int size, String search, String filter) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        UUID actorId = currentContext.requireUserId();
        boolean employeeOnly = leadAccessPolicy.isEmployee(actorId, tenantId);
        String normalizedFilter = filter == null ? "ALL" : filter.trim().toUpperCase();
        var result = contactRepository.search(tenantId, employeeOnly, actorId, normalizedFilter,
                search == null ? "" : search.trim(),
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100))));
        return PagedResponse.from(result, contact -> toConversation(tenantId, contact));
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        return contactRepository.sumUnread(tenantId);
    }

    @Transactional
    public List<WhatsAppMessageResponse> listMessages(UUID contactId) {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        WhatsAppContactEntity contact = ownedContact(tenantId, contactId);
        requireContactVisible(tenantId, contact);
        if (contact.getUnreadCount() > 0) {
            contact.markRead(clock.instant());
            contactRepository.save(contact);
        }
        return messageRepository.findByTenantIdAndContactIdOrderByCreatedAtAsc(tenantId, contactId)
                .stream().map(WhatsAppService::toMessageResponse).toList();
    }

    @Transactional
    public WhatsAppMessageResponse sendMessage(UUID contactId, SendMessageRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        WhatsAppContactEntity contact = ownedContact(tenantId, contactId);
        requireContactVisible(tenantId, contact);
        if (contact.isDoNotContact()) {
            throw AppException.unprocessable("DO_NOT_CONTACT", "This contact is marked Do not contact.");
        }
        Instant now = clock.instant();
        if (!within24h(contact, now)) {
            throw AppException.unprocessable("SESSION_EXPIRED",
                    "Session expired. Send a template message to restart the conversation.");
        }
        String mediaType = request.mediaType() == null || request.mediaType().isBlank()
                ? "TEXT" : request.mediaType().trim().toUpperCase();
        String body = request.body() == null ? "" : request.body();
        WhatsAppSenderService.SendResult result;
        if ("TEXT".equals(mediaType)) {
            result = senderService.sendText(tenantId, contact.getPhone(), body);
        } else if (senderService.isSandbox(tenantId)) {
            result = new WhatsAppSenderService.SendResult(true, "sandbox-" + UUID.randomUUID(), "DELIVERED", null);
        } else {
            result = new WhatsAppSenderService.SendResult(false, null, "FAILED",
                    "Media upload is not supported in live mode in this build; send text or a template.");
        }
        WhatsAppMessageEntity message = messageRepository.save(new WhatsAppMessageEntity(
                UUID.randomUUID(), tenantId, contactId, "OUT", body, mediaType, request.mediaUrl(),
                request.mediaName(), result.waMessageId(), result.ok() ? result.status() : "FAILED",
                result.ok() ? null : result.error(), now));
        contact.touchOutgoing(now);
        contactRepository.save(contact);
        recordLeadActivityForContact(tenantId, actorId, contact, "WHATSAPP_OUT",
                body.isBlank() ? "[" + mediaType.toLowerCase() + "]" : body, now);
        return toMessageResponse(message);
    }

    @Transactional
    public WhatsAppMessageResponse sendTemplate(UUID contactId, SendTemplateRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        UUID actorId = currentContext.requireUserId();
        WhatsAppContactEntity contact = ownedContact(tenantId, contactId);
        requireContactVisible(tenantId, contact);
        if (contact.isDoNotContact()) {
            throw AppException.unprocessable("DO_NOT_CONTACT", "This contact is marked Do not contact.");
        }
        WhatsAppTemplateEntity template = templateRepository.findByIdAndTenantId(
                        parseUuid(request.templateId()), tenantId)
                .orElseThrow(() -> AppException.notFound("TEMPLATE_NOT_FOUND", "Template is not available."));
        boolean sandbox = senderService.isSandbox(tenantId);
        if (!sandbox && !"APPROVED".equals(template.getStatus())) {
            throw AppException.unprocessable("TEMPLATE_NOT_APPROVED",
                    "Template must be approved by Meta before it can be sent.");
        }
        List<String> params = request.parameters() == null ? List.of() : request.parameters();
        var result = senderService.sendTemplate(tenantId, contact.getPhone(), template.getName(),
                template.getLanguage(), params);
        String rendered = renderTemplate(template.getBody(), params);
        Instant now = clock.instant();
        WhatsAppMessageEntity message = messageRepository.save(new WhatsAppMessageEntity(
                UUID.randomUUID(), tenantId, contactId, "OUT", rendered, "TEMPLATE", null, template.getName(),
                result.waMessageId(), result.ok() ? result.status() : "FAILED",
                result.ok() ? null : result.error(), now));
        contact.touchOutgoing(now);
        contactRepository.save(contact);
        recordLeadActivityForContact(tenantId, actorId, contact, "WHATSAPP_OUT",
                "[Template] " + rendered, now);
        return toMessageResponse(message);
    }

    @Transactional
    public ConversationResponse assignConversation(UUID contactId, AssignConversationRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_ASSIGN);
        WhatsAppContactEntity contact = ownedContact(tenantId, contactId);
        if (request.assignedUserId() != null) {
            membershipRepository.findByTenantIdAndUserIdAndStatus(tenantId, request.assignedUserId(), MembershipStatus.ACTIVE)
                    .orElseThrow(() -> AppException.notFound("MEMBER_NOT_FOUND", "Assignee is not an active workspace member."));
        }
        contact.assign(request.assignedUserId(), clock.instant());
        contactRepository.save(contact);
        return toConversation(tenantId, contact);
    }

    @Transactional
    public ConversationResponse updateTags(UUID contactId, UpdateTagsRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        WhatsAppContactEntity contact = ownedContact(tenantId, contactId);
        List<String> tags = new ArrayList<>();
        if (request.tags() != null) {
            for (String tag : request.tags()) {
                if (tag != null && !tag.isBlank()) {
                    String cleaned = tag.trim();
                    if (tags.stream().noneMatch(existing -> existing.equalsIgnoreCase(cleaned))) {
                        tags.add(cleaned);
                    }
                }
            }
        }
        contact.setTags(String.join(",", tags));
        contactRepository.save(contact);
        return toConversation(tenantId, contact);
    }

    @Transactional
    public CreateLeadResponse createLeadFromChat(UUID contactId) {
        UUID tenantId = requirePermission(Permission.LEAD_CREATE);
        WhatsAppContactEntity contact = ownedContact(tenantId, contactId);
        LeadEntity lead = ingestService.createLeadForContact(tenantId, contact, currentContext.requireUserId());
        if (lead == null) {
            throw AppException.unprocessable("LEAD_CREATE_FAILED",
                    "Could not create a lead (workspace needs a pipeline and an active member).");
        }
        return new CreateLeadResponse(contact.getId(), lead.getId());
    }

    @Transactional
    public SimulateResponse simulate(SimulateRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        var result = ingestService.ingestIncoming(tenantId, request.phone(), request.name(), request.text(),
                "TEXT", null, null, "sandbox-" + UUID.randomUUID(), currentContext.requireUserId());
        return new SimulateResponse(result.contact().getId(),
                result.lead() == null ? null : result.lead().getId(), result.message().getId());
    }

    // ---- Quick replies ----

    @Transactional(readOnly = true)
    public List<QuickReplyResponse> listQuickReplies() {
        UUID tenantId = requirePermission(Permission.LEAD_READ);
        return quickReplyRepository.findByTenantIdOrderByTitleAsc(tenantId).stream()
                .map(r -> new QuickReplyResponse(r.getId(), r.getTitle(), r.getText())).toList();
    }

    @Transactional
    public QuickReplyResponse createQuickReply(UpsertQuickReplyRequest request) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        var now = clock.instant();
        var reply = quickReplyRepository.save(new WhatsAppQuickReplyEntity(
                UUID.randomUUID(), tenantId, request.title().trim(), request.text().trim(), now, now));
        return new QuickReplyResponse(reply.getId(), reply.getTitle(), reply.getText());
    }

    @Transactional
    public void deleteQuickReply(UUID id) {
        UUID tenantId = requirePermission(Permission.LEAD_UPDATE);
        WhatsAppQuickReplyEntity reply = quickReplyRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> AppException.notFound("QUICK_REPLY_NOT_FOUND", "Quick reply is not available."));
        quickReplyRepository.delete(reply);
    }

    // ---- Templates ----

    @Transactional(readOnly = true)
    public List<TemplateResponse> listTemplates() {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        return templateRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
                .map(WhatsAppService::toTemplateResponse).toList();
    }

    @Transactional
    public TemplateResponse createTemplate(UpsertTemplateRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        var now = clock.instant();
        var template = templateRepository.save(new WhatsAppTemplateEntity(UUID.randomUUID(), tenantId,
                request.name().trim(), normalizeCategory(request.category()), trimmedOr(request.language(), "en"),
                request.body() == null ? "" : request.body(), normalizeTemplateStatus(request.status()), now, now));
        return toTemplateResponse(template);
    }

    @Transactional
    public TemplateResponse updateTemplate(UUID id, UpsertTemplateRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        var template = ownedTemplate(tenantId, id);
        template.update(request.name().trim(), normalizeCategory(request.category()),
                trimmedOr(request.language(), "en"), request.body() == null ? "" : request.body(),
                normalizeTemplateStatus(request.status()), clock.instant());
        templateRepository.save(template);
        return toTemplateResponse(template);
    }

    @Transactional
    public void deleteTemplate(UUID id) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        templateRepository.delete(ownedTemplate(tenantId, id));
    }

    @Transactional
    public TemplateResponse syncTemplate(UUID id) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        WhatsAppTemplateEntity template = ownedTemplate(tenantId, id);
        if (senderService.isSandbox(tenantId)) {
            template.setStatus("APPROVED", clock.instant());
        } else {
            String liveStatus = senderService.fetchTemplateStatus(tenantId, template.getName())
                    .orElseThrow(() -> AppException.badRequest("TEMPLATE_SYNC_FAILED",
                            "Could not fetch template status from Meta."));
            template.setStatus(mapMetaStatus(liveStatus), clock.instant());
        }
        templateRepository.save(template);
        return toTemplateResponse(template);
    }

    // ---- Automations ----

    @Transactional(readOnly = true)
    public List<AutomationResponse> listAutomations() {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        return automationRepository.findByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(this::toAutomationResponse).toList();
    }

    @Transactional
    public AutomationResponse createAutomation(UpsertAutomationRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        var now = clock.instant();
        var automation = automationRepository.save(new WhatsAppAutomationEntity(UUID.randomUUID(), tenantId,
                request.name().trim(), normalizeTrigger(request.triggerType()),
                toJson(request.triggerConfig(), "{}"), toJson(request.conditions(), "{}"),
                toJson(request.actions(), "[]"), request.active() != null && request.active(),
                0, null, currentContext.requireUserId(), now, now));
        return toAutomationResponse(automation);
    }

    @Transactional
    public AutomationResponse updateAutomation(UUID id, UpsertAutomationRequest request) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        var automation = ownedAutomation(tenantId, id);
        automation.update(request.name().trim(), normalizeTrigger(request.triggerType()),
                toJson(request.triggerConfig(), "{}"), toJson(request.conditions(), "{}"),
                toJson(request.actions(), "[]"),
                request.active() == null ? automation.isActive() : request.active(), clock.instant());
        automationRepository.save(automation);
        return toAutomationResponse(automation);
    }

    @Transactional
    public AutomationResponse setAutomationActive(UUID id, boolean active) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        var automation = ownedAutomation(tenantId, id);
        automation.update(automation.getName(), automation.getTriggerType(), automation.getTriggerConfig(),
                automation.getConditionsJson(), automation.getActionsJson(), active, clock.instant());
        automationRepository.save(automation);
        return toAutomationResponse(automation);
    }

    @Transactional
    public AutomationResponse duplicateAutomation(UUID id) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        var source = ownedAutomation(tenantId, id);
        var now = clock.instant();
        var copy = automationRepository.save(new WhatsAppAutomationEntity(UUID.randomUUID(), tenantId,
                source.getName() + " (copy)", source.getTriggerType(), source.getTriggerConfig(),
                source.getConditionsJson(), source.getActionsJson(), false, 0, null,
                currentContext.requireUserId(), now, now));
        return toAutomationResponse(copy);
    }

    @Transactional
    public void deleteAutomation(UUID id) {
        UUID tenantId = requirePermission(Permission.MARKETING_MANAGE);
        automationRepository.delete(ownedAutomation(tenantId, id));
    }

    @Transactional(readOnly = true)
    public PagedResponse<AutomationRunResponse> listRuns(int page, int size) {
        UUID tenantId = requirePermission(Permission.REPORT_READ);
        var result = runRepository.findByTenantIdOrderByStartedAtDesc(tenantId,
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100))));
        return PagedResponse.from(result, run -> new AutomationRunResponse(run.getId(), run.getAutomationId(),
                run.getAutomationName(), run.getLeadId(), run.getContactId(), run.getTriggerEvent(),
                run.getStatus(), run.getError(), run.getStartedAt(), run.getFinishedAt()));
    }

    // ---- Helpers ----

    private ConversationResponse toConversation(UUID tenantId, WhatsAppContactEntity contact) {
        LeadEntity lead = contact.getLeadId() == null ? null
                : leadRepository.findById(contact.getLeadId())
                        .filter(l -> l.getTenantId().equals(tenantId)).orElse(null);
        String stageName = null;
        String stageType = null;
        if (lead != null) {
            var stage = stageRepository.findByIdAndTenantIdAndPipelineId(lead.getStageId(), tenantId, lead.getPipelineId())
                    .orElse(null);
            stageName = stage == null ? null : stage.getName();
            stageType = stage == null ? null : stage.getStageType();
        }
        String sourceName = lead != null && lead.getSourceId() != null
                ? sourceRepository.findByIdAndTenantId(lead.getSourceId(), tenantId).map(s -> s.getName()).orElse(null)
                : null;
        String assignedName = contact.getAssignedUserId() == null ? null
                : userRepository.findById(contact.getAssignedUserId()).map(u -> u.getFullName()).orElse(null);
        String preview = messageRepository.findFirstByTenantIdAndContactIdOrderByCreatedAtDesc(tenantId, contact.getId())
                .map(m -> m.getBody() == null || m.getBody().isBlank() ? "[" + m.getMediaType().toLowerCase() + "]" : m.getBody())
                .orElse("");
        List<String> tags = contact.getTags() == null || contact.getTags().isBlank()
                ? List.of() : Arrays.stream(contact.getTags().split(",")).map(String::trim).filter(t -> !t.isBlank()).toList();
        return new ConversationResponse(contact.getId(), contact.getPhone(), contact.getDisplayName(),
                contact.getLeadId(), lead == null ? null : lead.getName(), stageName, stageType, sourceName,
                contact.getAssignedUserId(), assignedName, contact.isDoNotContact(), tags, preview,
                contact.getLastMessageAt(), contact.getLastCustomerMessageAt(), contact.getUnreadCount(),
                within24h(contact, clock.instant()));
    }

    private void recordLeadActivityForContact(UUID tenantId, UUID actorId, WhatsAppContactEntity contact,
                                              String action, String message, Instant now) {
        if (contact.getLeadId() == null) {
            return;
        }
        leadRepository.findByIdAndTenantIdAndStatus(contact.getLeadId(), tenantId, "ACTIVE").ifPresent(lead ->
                activityRepository.save(new LeadActivityEntity(UUID.randomUUID(), tenantId, lead.getId(), actorId,
                        action, Map.of(), Map.of("message", message), message, null, now)));
    }

    private WhatsAppContactEntity ownedContact(UUID tenantId, UUID contactId) {
        return contactRepository.findByIdAndTenantId(contactId, tenantId)
                .orElseThrow(() -> AppException.notFound("CONTACT_NOT_FOUND", "Conversation is not available in this workspace."));
    }

    private WhatsAppTemplateEntity ownedTemplate(UUID tenantId, UUID id) {
        return templateRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> AppException.notFound("TEMPLATE_NOT_FOUND", "Template is not available in this workspace."));
    }

    private WhatsAppAutomationEntity ownedAutomation(UUID tenantId, UUID id) {
        return automationRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> AppException.notFound("AUTOMATION_NOT_FOUND", "Automation is not available in this workspace."));
    }

    private void requireContactVisible(UUID tenantId, WhatsAppContactEntity contact) {
        UUID actorId = currentContext.requireUserId();
        if (leadAccessPolicy.isEmployee(actorId, tenantId)
                && contact.getAssignedUserId() != null && !contact.getAssignedUserId().equals(actorId)) {
            throw AppException.forbidden("CONTACT_ACCESS_DENIED", "Employees can access only conversations assigned to them or unassigned.");
        }
    }

    private static boolean within24h(WhatsAppContactEntity contact, Instant now) {
        return contact.getLastCustomerMessageAt() != null
                && contact.getLastCustomerMessageAt().isAfter(now.minusSeconds(24 * 3600L));
    }

    private static SettingsResponse toSettingsResponse(WhatsAppSettingsEntity settings) {
        String token = settings.getAccessToken();
        String last4 = token != null && token.length() >= 4 ? token.substring(token.length() - 4) : null;
        return new SettingsResponse(settings.getPhoneNumberId(), settings.getWabaId(),
                token != null && !token.isBlank(), last4,
                settings.getWebhookVerifyToken() != null && !settings.getWebhookVerifyToken().isBlank(),
                settings.isSandbox(), "/api/whatsapp/webhook");
    }

    private static WhatsAppMessageResponse toMessageResponse(WhatsAppMessageEntity m) {
        return new WhatsAppMessageResponse(m.getId(), m.getContactId(), m.getDirection(), m.getBody(),
                m.getMediaType(), m.getMediaUrl(), m.getMediaName(), m.getStatus(), m.getSendError(), m.getCreatedAt());
    }

    private static TemplateResponse toTemplateResponse(WhatsAppTemplateEntity t) {
        return new TemplateResponse(t.getId(), t.getName(), t.getCategory(), t.getLanguage(), t.getBody(),
                t.getStatus(), t.getCreatedAt(), t.getUpdatedAt());
    }

    private AutomationResponse toAutomationResponse(WhatsAppAutomationEntity a) {
        return new AutomationResponse(a.getId(), a.getName(), a.getTriggerType(),
                parseJson(a.getTriggerConfig(), "{}"), parseJson(a.getConditionsJson(), "{}"),
                parseJson(a.getActionsJson(), "[]"), a.isActive(), a.getRunsCount(), a.getLastRunAt(),
                a.getCreatedAt(), a.getUpdatedAt());
    }

    private JsonNode parseJson(String json, String fallback) {
        try {
            return objectMapper.readTree(json == null || json.isBlank() ? fallback : json);
        } catch (JsonProcessingException ex) {
            try {
                return objectMapper.readTree(fallback);
            } catch (JsonProcessingException ignored) {
                return objectMapper.createObjectNode();
            }
        }
    }

    private String toJson(JsonNode node, String fallback) {
        if (node == null || node.isNull()) {
            return fallback;
        }
        return node.toString();
    }

    private static String renderTemplate(String body, List<String> params) {
        String result = body == null ? "" : body;
        if (params != null) {
            for (int i = 0; i < params.size(); i++) {
                result = result.replace("{{" + (i + 1) + "}}", params.get(i) == null ? "" : params.get(i));
            }
        }
        return result;
    }

    private static String normalizeCategory(String category) {
        if (category == null || category.isBlank()) return "Utility";
        String value = category.trim();
        if ("Marketing".equalsIgnoreCase(value)) return "Marketing";
        if ("Utility".equalsIgnoreCase(value)) return "Utility";
        throw AppException.badRequest("INVALID_CATEGORY", "Category must be Marketing or Utility.");
    }

    private static String normalizeTemplateStatus(String status) {
        if (status == null || status.isBlank()) return "DRAFT";
        String value = status.trim().toUpperCase();
        return switch (value) {
            case "DRAFT", "PENDING", "APPROVED", "REJECTED" -> value;
            default -> throw AppException.badRequest("INVALID_STATUS", "Status must be Draft, Pending, Approved or Rejected.");
        };
    }

    private static String mapMetaStatus(String metaStatus) {
        if (metaStatus == null) return "PENDING";
        return switch (metaStatus.trim().toUpperCase()) {
            case "APPROVED" -> "APPROVED";
            case "REJECTED", "DISABLED" -> "REJECTED";
            default -> "PENDING";
        };
    }

    private static String normalizeTrigger(String triggerType) {
        String value = triggerType == null ? "" : triggerType.trim().toUpperCase();
        if (!TRIGGER_TYPES.contains(value)) {
            throw AppException.badRequest("INVALID_TRIGGER", "Unknown trigger type: " + triggerType);
        }
        return value;
    }

    private UUID requirePermission(Permission permission) {
        UUID tenantId = currentContext.requireActiveTenantId();
        authorizationService.requirePermission(currentContext.requireUserId(), tenantId, permission);
        return tenantId;
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (RuntimeException ex) {
            throw AppException.badRequest("INVALID_ID", "Invalid template id.");
        }
    }

    private static String trimmedOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
