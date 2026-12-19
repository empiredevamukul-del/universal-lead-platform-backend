package com.universalleads.modules.whatsapp.application;

import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import com.universalleads.modules.identity.infrastructure.MembershipRepository;
import com.universalleads.modules.leads.api.event.LeadAutomationEvents;
import com.universalleads.modules.leads.application.AssignmentService;
import org.springframework.context.ApplicationEventPublisher;
import com.universalleads.modules.leads.domain.LeadActivityEntity;
import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.domain.LeadSourceEntity;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.leads.infrastructure.LeadActivityRepository;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import com.universalleads.modules.whatsapp.domain.WhatsAppContactEntity;
import com.universalleads.modules.whatsapp.domain.WhatsAppMessageEntity;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppContactRepository;
import com.universalleads.modules.whatsapp.infrastructure.WhatsAppMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class WhatsAppIngestService {

    private static final Set<String> OPT_OUT_WORDS = Set.of("STOP", "UNSUBSCRIBE", "UNSUBSCRIBE ALL", "OPT OUT", "OPT-OUT");

    private final WhatsAppContactRepository contactRepository;
    private final WhatsAppMessageRepository messageRepository;
    private final LeadRepository leadRepository;
    private final PipelineRepository pipelineRepository;
    private final PipelineStageRepository stageRepository;
    private final LeadSourceRepository sourceRepository;
    private final MembershipRepository membershipRepository;
    private final LeadActivityRepository activityRepository;
    private final AssignmentService assignmentService;
    private final WhatsAppAutomationEngineService automationEngine;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public WhatsAppIngestService(WhatsAppContactRepository contactRepository,
                                 WhatsAppMessageRepository messageRepository,
                                 LeadRepository leadRepository,
                                 PipelineRepository pipelineRepository,
                                 PipelineStageRepository stageRepository,
                                 LeadSourceRepository sourceRepository,
                                 MembershipRepository membershipRepository,
                                 LeadActivityRepository activityRepository,
                                 AssignmentService assignmentService,
                                 WhatsAppAutomationEngineService automationEngine,
                                 ApplicationEventPublisher eventPublisher,
                                 Clock clock) {
        this.contactRepository = contactRepository;
        this.messageRepository = messageRepository;
        this.leadRepository = leadRepository;
        this.pipelineRepository = pipelineRepository;
        this.stageRepository = stageRepository;
        this.sourceRepository = sourceRepository;
        this.membershipRepository = membershipRepository;
        this.activityRepository = activityRepository;
        this.assignmentService = assignmentService;
        this.automationEngine = automationEngine;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    public record IngestResult(WhatsAppContactEntity contact, LeadEntity lead, WhatsAppMessageEntity message) {
    }

    @Transactional
    public IngestResult ingestIncoming(UUID tenantId, String phoneRaw, String displayName, String text,
                                       String mediaType, String mediaUrl, String mediaName, String waMessageId,
                                       UUID actorId) {
        Instant now = clock.instant();
        String phone = digitsOnly(phoneRaw);
        WhatsAppContactEntity contact = contactRepository.findByTenantIdAndPhone(tenantId, phone)
                .orElseGet(() -> contactRepository.save(new WhatsAppContactEntity(
                        UUID.randomUUID(), tenantId, phone, trimmed(displayName), null, null, false, "",
                        null, null, 0, now, now)));

        LeadEntity lead = contact.getLeadId() == null ? null
                : leadRepository.findByIdAndTenantIdAndStatus(contact.getLeadId(), tenantId, "ACTIVE").orElse(null);
        if (lead == null) {
            lead = findLeadByPhone(tenantId, phone).orElse(null);
            if (lead != null) {
                contact.linkLead(lead.getId(), now);
            }
        }
        if (lead == null) {
            lead = createLeadForContactInternal(tenantId, contact, actorId, now);
        }

        String body = text == null ? "" : text;
        WhatsAppMessageEntity message = messageRepository.save(new WhatsAppMessageEntity(
                UUID.randomUUID(), tenantId, contact.getId(), "IN", body,
                mediaType == null ? "TEXT" : mediaType, mediaUrl, mediaName, waMessageId,
                "RECEIVED", null, now));

        contact.touchIncoming(displayName, now);

        String normalized = body.trim().toUpperCase();
        boolean optOut = OPT_OUT_WORDS.contains(normalized);
        if (optOut) {
            contact.markDoNotContact(now);
        }
        contactRepository.save(contact);

        if (lead != null) {
            String activityText = body.isBlank() ? "[" + (mediaType == null ? "Message" : mediaType.toLowerCase()) + "]" : body;
            recordLeadActivity(tenantId, actorId, lead, "WHATSAPP_IN", truncate(activityText, 500), now);
            if (optOut) {
                recordLeadActivity(tenantId, actorId, lead, "WHATSAPP_OPT_OUT",
                        "Contact opted out via WhatsApp (STOP) — marked Do not contact", now);
            }
        }
        automationEngine.onIncomingMessage(tenantId, contact.getId(), lead == null ? null : lead.getId(), body);
        return new IngestResult(contact, lead, message);
    }

    @Transactional
    public LeadEntity createLeadForContact(UUID tenantId, WhatsAppContactEntity contact, UUID actorId) {
        Instant now = clock.instant();
        LeadEntity lead = createLeadForContactInternal(tenantId, contact, actorId, now);
        if (lead != null) {
            recordLeadActivity(tenantId, actorId, lead, "WHATSAPP_LEAD_CREATED",
                    "Lead created from WhatsApp chat", now);
        }
        return lead;
    }

    @Transactional
    public void updateMessageStatus(UUID tenantId, String waMessageId, String rawStatus) {
        if (waMessageId == null || waMessageId.isBlank() || rawStatus == null) {
            return;
        }
        String mapped = switch (rawStatus.trim().toLowerCase()) {
            case "sent" -> "SENT";
            case "delivered" -> "DELIVERED";
            case "read" -> "READ";
            case "failed" -> "FAILED";
            default -> null;
        };
        if (mapped == null) {
            return;
        }
        messageRepository.findByTenantIdAndWaMessageId(tenantId, waMessageId)
                .ifPresent(message -> {
                    message.updateStatus(mapped, null);
                    messageRepository.save(message);
                });
    }

    private LeadEntity createLeadForContactInternal(UUID tenantId, WhatsAppContactEntity contact,
                                                    UUID actorId, Instant now) {
        if (contact.getLeadId() != null) {
            Optional<LeadEntity> existing = leadRepository.findByIdAndTenantIdAndStatus(
                    contact.getLeadId(), tenantId, "ACTIVE");
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        Optional<PipelineEntity> pipeline = pipelineRepository.findByTenantIdAndStatusOrderByNameAsc(tenantId, "ACTIVE")
                .stream().findFirst();
        if (pipeline.isEmpty()) {
            pipeline = pipelineRepository.findByTenantIdOrderByCreatedAtAsc(tenantId).stream().findFirst();
        }
        if (pipeline.isEmpty()) {
            return null;
        }
        List<PipelineStageEntity> stages = stageRepository
                .findByTenantIdAndPipelineIdOrderByPositionAsc(tenantId, pipeline.get().getId());
        PipelineStageEntity stage = stages.stream()
                .filter(s -> !"CONVERTED".equals(s.getStageType()) && !"LOST".equals(s.getStageType()))
                .findFirst()
                .or(() -> stages.stream().findFirst())
                .orElse(null);
        if (stage == null) {
            return null;
        }
        UUID createdBy = actorId != null ? actorId : systemActorId(tenantId);
        if (createdBy == null) {
            return null;
        }
        LeadSourceEntity source = sourceRepository.findByTenantIdAndNameIgnoreCase(tenantId, "WhatsApp")
                .orElseGet(() -> sourceRepository.save(new LeadSourceEntity(
                        UUID.randomUUID(), tenantId, "WhatsApp", null, true, false, now, now)));
        String name = contact.getDisplayName() != null && !contact.getDisplayName().isBlank()
                ? contact.getDisplayName().trim() : contact.getPhone();
        LeadEntity lead = new LeadEntity(UUID.randomUUID(), tenantId, pipeline.get().getId(), stage.getId(),
                null, name, contact.getPhone(), null, null, null, "INR", null, "ACTIVE", createdBy, now, now, null);
        lead.updateBranding(null, source.getId(), null, null, null, null, now);
        leadRepository.save(lead);
        assignmentService.tryAssign(tenantId, lead, createdBy);
        lead = leadRepository.findById(lead.getId()).orElse(lead);
        recordLeadActivity(tenantId, createdBy, lead, "LEAD_CREATED",
                "Lead created from WhatsApp message", now);
        eventPublisher.publishEvent(new LeadAutomationEvents.LeadCreated(tenantId, lead.getId(), createdBy));
        contact.linkLead(lead.getId(), now);
        contactRepository.save(contact);
        return lead;
    }

    private Optional<LeadEntity> findLeadByPhone(UUID tenantId, String phone) {
        String digits = digitsOnly(phone);
        String suffix = digits.length() > 10 ? digits.substring(digits.length() - 10) : digits;
        if (suffix.isBlank()) {
            return Optional.empty();
        }
        return leadRepository.findByTenantIdAndPhoneSuffix(tenantId, suffix, phone).stream().findFirst();
    }

    private UUID systemActorId(UUID tenantId) {
        var memberships = membershipRepository.findByTenantIdAndStatus(tenantId, MembershipStatus.ACTIVE);
        return memberships.stream()
                .sorted(Comparator.comparingInt(m -> roleRank(m.getRole() == null ? "" : m.getRole().name())))
                .map(m -> m.getUserId())
                .findFirst()
                .orElse(null);
    }

    private static int roleRank(String role) {
        return switch (role) {
            case "OWNER" -> 0;
            case "ADMIN" -> 1;
            case "MANAGER" -> 2;
            default -> 3;
        };
    }

    private void recordLeadActivity(UUID tenantId, UUID actorId, LeadEntity lead, String action,
                                    String message, Instant now) {
        activityRepository.save(new LeadActivityEntity(UUID.randomUUID(), tenantId, lead.getId(), actorId,
                action, Map.of(), Map.of("message", message), message, null, now));
    }

    static String digitsOnly(String phone) {
        return phone == null ? "" : phone.replaceAll("\\D", "");
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String truncate(String value, int max) {
        return value.length() > max ? value.substring(0, max) : value;
    }
}
