package com.universalleads.modules.whatsapp.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.universalleads.modules.clients.domain.ClientEntity;
import com.universalleads.modules.clients.infrastructure.ClientRepository;
import com.universalleads.modules.followups.domain.FollowUpEntity;
import com.universalleads.modules.followups.infrastructure.FollowUpRepository;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.identity.infrastructure.UserAccountRepository;
import com.universalleads.modules.leads.api.event.LeadAutomationEvents;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import com.universalleads.modules.leads.infrastructure.CampaignRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import com.universalleads.modules.whatsapp.domain.WhatsAppAutomationEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppAutomationRunEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppContactEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppMessageEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppTemplateEntity;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppAutomationRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppAutomationRunRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppContactRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppMessageRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppTemplateRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * WhatsApp automation engine. Runs after lead transactions commit, on a single
 * background thread, so webhook responses are never blocked by action delays.
 * Safety: never sends to do-not-contact numbers, and at most one run per
 * automation+lead per hour (rate limit checked before any send).
 */
@Service
public class WhatsAppAutomationEngineService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final WhatsAppAutomationRepository automationRepository;
    private final WhatsAppAutomationRunRepository runRepository;
    private final WhatsAppTemplateRepository templateRepository;
    private final WhatsAppContactRepository contactRepository;
    private final WhatsAppMessageRepository messageRepository;
    private final LeadRepository leadRepository;
    private final LeadActivityRepository activityRepository;
    private final PipelineStageRepository stageRepository;
    private final LeadSourceRepository sourceRepository;
    private final CampaignRepository campaignRepository;
    private final MembershipRepository membershipRepository;
    private final UserAccountRepository userRepository;
    private final FollowUpRepository followUpRepository;
    private final ClientRepository clientRepository;
    private final WhatsAppSenderService senderService;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "whatsapp-automation-engine");
        thread.setDaemon(true);
        return thread;
    });

    public WhatsAppAutomationEngineService(WhatsAppAutomationRepository automationRepository,
                                           WhatsAppAutomationRunRepository runRepository,
                                           WhatsAppTemplateRepository templateRepository,
                                           WhatsAppContactRepository contactRepository,
                                           WhatsAppMessageRepository messageRepository,
                                           LeadRepository leadRepository,
                                           LeadActivityRepository activityRepository,
                                           PipelineStageRepository stageRepository,
                                           LeadSourceRepository sourceRepository,
                                           CampaignRepository campaignRepository,
                                           MembershipRepository membershipRepository,
                                           UserAccountRepository userRepository,
                                           FollowUpRepository followUpRepository,
                                           ClientRepository clientRepository,
                                           WhatsAppSenderService senderService,
                                           PlatformTransactionManager transactionManager,
                                           Clock clock) {
        this.automationRepository = automationRepository;
        this.runRepository = runRepository;
        this.templateRepository = templateRepository;
        this.contactRepository = contactRepository;
        this.messageRepository = messageRepository;
        this.leadRepository = leadRepository;
        this.activityRepository = activityRepository;
        this.stageRepository = stageRepository;
        this.sourceRepository = sourceRepository;
        this.campaignRepository = campaignRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.followUpRepository = followUpRepository;
        this.clientRepository = clientRepository;
        this.senderService = senderService;
        this.clock = clock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // ---- Event entry points ----

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLeadCreated(LeadAutomationEvents.LeadCreated event) {
        submit(() -> executeTrigger("NEW_LEAD_CREATED", event.tenantId(), event.leadId(), null, null));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLeadStatusChanged(LeadAutomationEvents.LeadStatusChanged event) {
        submit(() -> executeTrigger("LEAD_STATUS_CHANGED", event.tenantId(), event.leadId(), null, null));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFollowUpCreated(LeadAutomationEvents.FollowUpCreated event) {
        submit(() -> executeTrigger("FOLLOWUP_CREATED", event.tenantId(), event.leadId(), null, null));
    }

    public void onIncomingMessage(UUID tenantId, UUID contactId, UUID leadId, String text) {
        submit(() -> {
            executeTrigger("MESSAGE_RECEIVED", tenantId, leadId, contactId, text);
            executeTrigger("KEYWORD_MATCH", tenantId, leadId, contactId, text);
        });
    }

    @Scheduled(fixedDelay = 300_000)
    public void checkMissedFollowups() {
        Instant now = clock.instant();
        try {
            for (FollowUpEntity followUp : followUpRepository.findByStatusAndScheduledAtBefore(
                    FollowUpEntity.STATUS_PENDING, now)) {
                submit(() -> executeTrigger("FOLLOWUP_MISSED", followUp.getTenantId(), followUp.getLeadId(), null, null));
            }
        } catch (RuntimeException ignored) {
            // Scheduled scans are best-effort; next tick retries.
        }
    }

    @Scheduled(fixedDelay = 900_000)
    public void checkNoReply() {
        try {
            for (WhatsAppAutomationEntity automation : automationRepository.findByActiveTrueAndTriggerType("NO_REPLY")) {
                int hours = triggerConfigInt(automation.getTriggerConfig(), "noReplyHours", 24);
                Instant cutoff = clock.instant().minusSeconds(hours * 3600L);
                for (WhatsAppContactEntity contact : contactRepository.findByTenantIdAndDoNotContactFalse(automation.getTenantId())) {
                    if (contact.getLeadId() == null || contact.getLastCustomerMessageAt() == null) {
                        continue;
                    }
                    boolean awaitingReply = contact.getLastMessageAt() == null
                            || !contact.getLastMessageAt().isAfter(contact.getLastCustomerMessageAt());
                    if (awaitingReply && contact.getLastCustomerMessageAt().isBefore(cutoff)) {
                        UUID tenantId = automation.getTenantId();
                        UUID leadId = contact.getLeadId();
                        UUID contactId = contact.getId();
                        submit(() -> executeTrigger("NO_REPLY", tenantId, leadId, contactId, null));
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Best-effort scheduled scan.
        }
    }

    // ---- Execution ----

    private void submit(Runnable task) {
        executor.submit(() -> transactionTemplate.executeWithoutResult(status -> task.run()));
    }

    private void executeTrigger(String triggerType, UUID tenantId, UUID leadId, UUID contactId, String messageText) {
        List<WhatsAppAutomationEntity> automations =
                automationRepository.findByTenantIdAndActiveTrueAndTriggerType(tenantId, triggerType);
        for (WhatsAppAutomationEntity automation : automations) {
            try {
                executeOne(automation, leadId, contactId, messageText);
            } catch (RuntimeException ex) {
                // One automation failing must not stop the others.
                saveRun(automation, leadId, contactId, triggerType, "FAILED",
                        truncate(safeMessage(ex), 900), clock.instant(), clock.instant());
            }
        }
    }

    private void executeOne(WhatsAppAutomationEntity automation, UUID leadId, UUID contactId, String messageText) {
        Instant startedAt = clock.instant();
        LeadEntity lead = leadId == null ? null
                : leadRepository.findByIdAndTenantIdAndStatus(leadId, automation.getTenantId(), "ACTIVE").orElse(null);
        WhatsAppContactEntity contact = contactId == null
                ? (lead == null ? null : contactRepository.findByTenantIdAndLeadId(automation.getTenantId(), lead.getId()).orElse(null))
                : contactRepository.findByIdAndTenantId(contactId, automation.getTenantId()).orElse(null);

        if ("KEYWORD_MATCH".equals(automation.getTriggerType())) {
            String keyword = triggerConfigText(automation.getTriggerConfig(), "keyword");
            if (keyword == null || keyword.isBlank()
                    || messageText == null || !messageText.toLowerCase().contains(keyword.toLowerCase())) {
                return;
            }
        }
        if (!conditionsMatch(automation, lead)) {
            return;
        }
        UUID rateLeadId = lead == null ? null : lead.getId();
        if (rateLeadId != null) {
            long recentRuns = runRepository.countByTenantIdAndAutomationIdAndLeadIdAndStartedAtAfter(
                    automation.getTenantId(), automation.getId(), rateLeadId, startedAt.minusSeconds(3600));
            if (recentRuns > 0) {
                return; // Rate limit: at most 1 automated run per lead per automation per hour.
            }
        }

        List<String> errors = new ArrayList<>();
        JsonNode actions = parseArray(automation.getActionsJson());
        boolean hasSendAction = false;
        for (JsonNode node : actions) {
            String type = node.path("type").asText("");
            if (type.startsWith("SEND_")) hasSendAction = true;
        }
        if (hasSendAction && contact != null && contact.isDoNotContact()) {
            saveRun(automation, rateLeadId, contact.getId(), automation.getTriggerType(), "FAILED",
                    "Contact is marked Do not contact; message not sent.", startedAt, clock.instant());
            return;
        }

        for (JsonNode action : actions) {
            try {
                long delayMinutes = action.path("delayMinutes").asLong(0);
                if (delayMinutes > 0) {
                    Thread.sleep(Math.min(delayMinutes, 60) * 60_000L);
                }
                executeAction(automation, action, lead, contact, errors);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                errors.add("Interrupted during action delay");
                break;
            } catch (RuntimeException ex) {
                errors.add(safeMessage(ex));
            }
        }

        Instant finishedAt = clock.instant();
        saveRun(automation, rateLeadId, contact == null ? null : contact.getId(), automation.getTriggerType(),
                errors.isEmpty() ? "SUCCESS" : "FAILED",
                errors.isEmpty() ? null : truncate(String.join("; ", errors), 900), startedAt, finishedAt);
    }

    private void executeAction(WhatsAppAutomationEntity automation, JsonNode action, LeadEntity lead,
                               WhatsAppContactEntity contact, List<String> errors) {
        String type = action.path("type").asText("");
        Instant now = clock.instant();
        switch (type) {
            case "SEND_TEXT" -> {
                if (contact == null) {
                    errors.add("No WhatsApp contact for this lead");
                    return;
                }
                if (!within24h(contact, now)) {
                    errors.add("Outside the 24-hour window; template message required");
                    return;
                }
                String body = substitute(textField(action, "text", "message"), lead);
                var result = senderService.sendText(automation.getTenantId(), contact.getPhone(), body);
                saveOutgoingMessage(automation, contact, body, "TEXT", null, null, result);
                if (lead != null) {
                    recordActivity(automation.getTenantId(), automation.getCreatedBy(), lead, "WHATSAPP_OUT", body, now);
                }
                if (!result.ok()) errors.add(result.error());
            }
            case "SEND_TEMPLATE" -> {
                if (contact == null) {
                    errors.add("No WhatsApp contact for this lead");
                    return;
                }
                WhatsAppTemplateEntity template = resolveTemplate(automation.getTenantId(), action);
                if (template == null) {
                    errors.add("Template not found");
                    return;
                }
                boolean sandbox = senderService.isSandbox(automation.getTenantId());
                if (!sandbox && !"APPROVED".equals(template.getStatus())) {
                    errors.add("Template '" + template.getName() + "' is not approved by Meta");
                    return;
                }
                List<String> params = new ArrayList<>();
                JsonNode paramNodes = action.path("parameters");
                if (paramNodes.isArray()) {
                    for (JsonNode param : paramNodes) {
                        params.add(substitute(param.asText(""), lead));
                    }
                }
                var result = senderService.sendTemplate(automation.getTenantId(), contact.getPhone(),
                        template.getName(), template.getLanguage(), params);
                String rendered = renderTemplate(template.getBody(), params);
                saveOutgoingMessage(automation, contact, rendered, "TEMPLATE", null, template.getName(), result);
                if (lead != null) {
                    recordActivity(automation.getTenantId(), automation.getCreatedBy(), lead, "WHATSAPP_OUT",
                            "[Template] " + rendered, now);
                }
                if (!result.ok()) errors.add(result.error());
            }
            case "ASSIGN" -> {
                if (lead == null) {
                    errors.add("No lead to assign");
                    return;
                }
                String userIdText = textField(action, "assignedUserId", "userId");
                if (userIdText == null || userIdText.isBlank()) {
                    errors.add("Assign action has no employee");
                    return;
                }
                UUID userId = UUID.fromString(userIdText);
                lead.changeOwner(userId, now);
                leadRepository.save(lead);
                String name = userRepository.findById(userId).map(u -> u.getFullName()).orElse("employee");
                recordActivity(automation.getTenantId(), automation.getCreatedBy(), lead, "LEAD_ASSIGNED",
                        "Assigned to " + name + " by automation: " + automation.getName(), now);
            }
            case "CHANGE_STATUS" -> {
                if (lead == null) {
                    errors.add("No lead to change status");
                    return;
                }
                String stageIdText = textField(action, "stageId", "statusId");
                if (stageIdText == null || stageIdText.isBlank()) {
                    errors.add("Change status action has no target stage");
                    return;
                }
                var target = stageRepository.findByIdAndTenantIdAndPipelineId(
                                UUID.fromString(stageIdText), automation.getTenantId(), lead.getPipelineId())
                        .orElse(null);
                if (target == null) {
                    errors.add("Target stage not found in lead pipeline");
                    return;
                }
                if ("LOST".equals(target.getStageType())) {
                    errors.add("Marking Lost from automation needs a reason; skipped");
                    return;
                }
                var current = stageRepository.findByIdAndTenantIdAndPipelineId(
                        lead.getStageId(), automation.getTenantId(), lead.getPipelineId()).orElse(null);
                lead.changeStage(target.getId(), now);
                lead.applyStageOutcome(target.getStageType(), null, now);
                leadRepository.save(lead);
                if ("CONVERTED".equals(target.getStageType())) {
                    ensureClient(automation.getTenantId(), lead, now);
                }
                recordActivity(automation.getTenantId(), automation.getCreatedBy(), lead, "LEAD_STAGE_CHANGED",
                        "Status changed from " + (current == null ? "previous status" : current.getName())
                                + " to " + target.getName(), now);
            }
            case "ADD_TAG" -> {
                if (contact == null) {
                    errors.add("No WhatsApp contact to tag");
                    return;
                }
                String tag = textField(action, "tag", "value");
                if (tag == null || tag.isBlank()) {
                    errors.add("Add tag action has no tag");
                    return;
                }
                List<String> tags = new ArrayList<>();
                if (contact.getTags() != null && !contact.getTags().isBlank()) {
                    tags.addAll(List.of(contact.getTags().split(",")));
                }
                String cleaned = tag.trim();
                if (tags.stream().noneMatch(existing -> existing.trim().equalsIgnoreCase(cleaned))) {
                    tags.add(cleaned);
                }
                contact.setTags(String.join(",", tags));
                contactRepository.save(contact);
            }
            case "CREATE_FOLLOWUP" -> {
                if (lead == null) {
                    errors.add("No lead to create a follow-up for");
                    return;
                }
                long hours = action.path("delayHours").asLong(24);
                Instant at = now.plusSeconds(hours * 3600L);
                String note = textField(action, "note", "message");
                followUpRepository.save(new FollowUpEntity(UUID.randomUUID(), automation.getTenantId(), lead.getId(),
                        note == null || note.isBlank() ? "Call with " + lead.getName() : note, "Call",
                        lead.getOwnerId(), at, FollowUpEntity.STATUS_PENDING, note, automation.getCreatedBy(), null, now, now));
                if (lead.getNextFollowupAt() == null || at.isBefore(lead.getNextFollowupAt())) {
                    lead.scheduleFollowup(at, note, now);
                    leadRepository.save(lead);
                }
                recordActivity(automation.getTenantId(), automation.getCreatedBy(), lead, "FOLLOWUP_SCHEDULED",
                        "Follow-up scheduled by automation for " + at, now);
            }
            case "NOTIFY_ASSIGNEE" -> {
                if (lead == null) {
                    errors.add("No lead to notify about");
                    return;
                }
                String message = textField(action, "message", "text");
                String text = message == null || message.isBlank()
                        ? "Automation notification (" + automation.getName() + "): please follow up on this lead."
                        : substitute(message, lead);
                recordActivity(automation.getTenantId(), automation.getCreatedBy(), lead, "AUTOMATION_NOTIFICATION", text, now);
            }
            default -> errors.add("Unknown action type: " + type);
        }
    }

    private void saveOutgoingMessage(WhatsAppAutomationEntity automation, WhatsAppContactEntity contact, String body,
                                     String mediaType, String mediaUrl, String mediaName,
                                     WhatsAppSenderService.SendResult result) {
        Instant now = clock.instant();
        messageRepository.save(new WhatsAppMessageEntity(UUID.randomUUID(), automation.getTenantId(), contact.getId(),
                "OUT", body, mediaType, mediaUrl, mediaName, result.waMessageId(),
                result.ok() ? result.status() : "FAILED", result.ok() ? null : result.error(), now));
        contact.touchOutgoing(now);
        contactRepository.save(contact);
    }

    private WhatsAppTemplateEntity resolveTemplate(UUID tenantId, JsonNode action) {
        String templateId = textField(action, "templateId");
        if (templateId != null && !templateId.isBlank()) {
            try {
                var byId = templateRepository.findByIdAndTenantId(UUID.fromString(templateId), tenantId);
                if (byId.isPresent()) return byId.get();
            } catch (RuntimeException ignored) {
                // fall through to name lookup
            }
        }
        String name = textField(action, "templateName", "name");
        if (name == null || name.isBlank()) {
            return null;
        }
        return templateRepository.findByTenantIdAndNameIgnoreCase(tenantId, name).orElse(null);
    }

    private boolean conditionsMatch(WhatsAppAutomationEntity automation, LeadEntity lead) {
        JsonNode conditions = parseObject(automation.getConditionsJson());
        if (conditions == null || lead == null) {
            // Lead-scoped conditions cannot match without a lead; empty conditions still run.
            return lead != null || conditions == null || conditions.isEmpty();
        }
        String sourceId = textField(conditions, "sourceId");
        if (sourceId != null && !sourceId.isBlank() && !sourceId.equals(String.valueOf(lead.getSourceId()))) {
            return false;
        }
        String sourceName = textField(conditions, "sourceName", "source");
        if (sourceName != null && !sourceName.isBlank()) {
            String actual = lead.getSourceId() == null ? null
                    : sourceRepository.findByIdAndTenantId(lead.getSourceId(), automation.getTenantId())
                            .map(s -> s.getName()).orElse(null);
            if (actual == null || !actual.equalsIgnoreCase(sourceName)) return false;
        }
        String campaignId = textField(conditions, "campaignId");
        if (campaignId != null && !campaignId.isBlank() && !campaignId.equals(String.valueOf(lead.getCampaignId()))) {
            return false;
        }
        String campaignName = textField(conditions, "campaignName", "campaign");
        if (campaignName != null && !campaignName.isBlank()) {
            String actual = lead.getCampaignId() == null ? null
                    : campaignRepository.findByIdAndTenantId(lead.getCampaignId(), automation.getTenantId())
                            .map(c -> c.getName()).orElse(null);
            if (actual == null || !actual.equalsIgnoreCase(campaignName)) return false;
        }
        var stage = stageRepository.findByIdAndTenantIdAndPipelineId(
                lead.getStageId(), automation.getTenantId(), lead.getPipelineId()).orElse(null);
        String statusId = textField(conditions, "statusId", "stageId");
        if (statusId != null && !statusId.isBlank() && !statusId.equals(String.valueOf(lead.getStageId()))) {
            return false;
        }
        String stageType = textField(conditions, "stageType");
        if (stageType != null && !stageType.isBlank() && (stage == null || !stageType.equalsIgnoreCase(stage.getStageType()))) {
            return false;
        }
        String statusName = textField(conditions, "statusName", "status");
        if (statusName != null && !statusName.isBlank() && (stage == null || !stage.getName().equalsIgnoreCase(statusName))) {
            return false;
        }
        String assigned = textField(conditions, "assignedUserId", "assigneeId");
        if (assigned != null && !assigned.isBlank() && !assigned.equals(String.valueOf(lead.getOwnerId()))) {
            return false;
        }
        if (conditions.path("workingHoursOnly").asBoolean(false)) {
            ZonedDateTime istNow = ZonedDateTime.ofInstant(clock.instant(), IST);
            LocalTime start = parseTime(textField(conditions, "workStart", "startTime"), LocalTime.of(9, 0));
            LocalTime end = parseTime(textField(conditions, "workEnd", "endTime"), LocalTime.of(19, 0));
            LocalTime time = istNow.toLocalTime();
            if (time.isBefore(start) || !time.isBefore(end)) {
                return false;
            }
            JsonNode days = conditions.path("workDays");
            int today = istNow.getDayOfWeek().getValue(); // 1=Mon .. 7=Sun
            if (days.isArray() && days.size() > 0) {
                boolean allowed = false;
                for (JsonNode day : days) {
                    if (day.asInt() == today) allowed = true;
                }
                if (!allowed) return false;
            } else if (today == DayOfWeek.SUNDAY.getValue()) {
                return false;
            }
        }
        return true;
    }

    private boolean within24h(WhatsAppContactEntity contact, Instant now) {
        return contact.getLastCustomerMessageAt() != null
                && contact.getLastCustomerMessageAt().isAfter(now.minusSeconds(24 * 3600L));
    }

    private String substitute(String text, LeadEntity lead) {
        if (text == null) return "";
        String result = text;
        String leadName = lead == null ? "" : lead.getName();
        String company = lead == null || lead.getCompany() == null ? "" : lead.getCompany();
        String phone = lead == null || lead.getPhone() == null ? "" : lead.getPhone();
        String assignee = "";
        if (lead != null && lead.getOwnerId() != null) {
            assignee = userRepository.findById(lead.getOwnerId()).map(u -> u.getFullName()).orElse("");
        }
        result = result.replace("{{lead_name}}", leadName)
                .replace("{{company}}", company)
                .replace("{{assignee_name}}", assignee)
                .replace("{{phone}}", phone);
        return result;
    }

    private static String renderTemplate(String body, List<String> params) {
        String result = body == null ? "" : body;
        for (int i = 0; i < params.size(); i++) {
            result = result.replace("{{" + (i + 1) + "}}", params.get(i));
        }
        return result;
    }

    private void ensureClient(UUID tenantId, LeadEntity lead, Instant now) {
        if (clientRepository.existsByTenantIdAndLeadId(tenantId, lead.getId())) {
            return;
        }
        Instant convertedAt = lead.getConvertedAt() == null ? now : lead.getConvertedAt();
        clientRepository.save(new ClientEntity(UUID.randomUUID(), tenantId, lead.getId(), lead.getName(),
                lead.getEmail(), lead.getPhone(), lead.getCompany(), null, lead.getOwnerId(), "ACTIVE",
                convertedAt, now, now));
    }

    private void recordActivity(UUID tenantId, UUID actorId, LeadEntity lead, String action, String message, Instant now) {
        activityRepository.save(new LeadActivityEntity(UUID.randomUUID(), tenantId, lead.getId(), actorId,
                action, Map.of(), Map.of("message", message), message, null, now));
    }

    private void saveRun(WhatsAppAutomationEntity automation, UUID leadId, UUID contactId, String triggerEvent,
                         String status, String error, Instant startedAt, Instant finishedAt) {
        runRepository.save(new WhatsAppAutomationRunEntity(UUID.randomUUID(), automation.getTenantId(),
                automation.getId(), automation.getName(), leadId, contactId, triggerEvent, status, error,
                startedAt, finishedAt));
        automation.recordRun(finishedAt);
        automationRepository.save(automation);
    }

    private JsonNode parseObject(String json) {
        try {
            return objectMapper.readTree(json == null || json.isBlank() ? "{}" : json);
        } catch (Exception ex) {
            return objectMapper.createObjectNode();
        }
    }

    private JsonNode parseArray(String json) {
        try {
            JsonNode node = objectMapper.readTree(json == null || json.isBlank() ? "[]" : json);
            return node.isArray() ? node : objectMapper.createArrayNode();
        } catch (Exception ex) {
            return objectMapper.createArrayNode();
        }
    }

    private int triggerConfigInt(String configJson, String field, int fallback) {
        try {
            JsonNode node = objectMapper.readTree(configJson == null ? "{}" : configJson);
            return node.path(field).asInt(fallback);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private String triggerConfigText(String configJson, String field) {
        try {
            JsonNode node = objectMapper.readTree(configJson == null ? "{}" : configJson);
            String value = node.path(field).asText(null);
            return value == null || value.isBlank() ? null : value;
        } catch (Exception ex) {
            return null;
        }
    }

    private static String textField(JsonNode node, String... fields) {
        if (node == null) return null;
        for (String field : fields) {
            JsonNode value = node.path(field);
            if (!value.isMissingNode() && !value.isNull()) {
                return value.asText(null);
            }
        }
        return null;
    }

    private static LocalTime parseTime(String value, LocalTime fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return LocalTime.parse(value.trim().length() == 5 ? value.trim() + ":00" : value.trim());
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    private static String safeMessage(RuntimeException ex) {
        return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() > max ? value.substring(0, max) : value;
    }
}
