package com.universalleads.modules.leads.application;

import com.universalleads.modules.audit.api.AuditService;
import com.universalleads.modules.identity.api.WorkspaceCreatedEvent;
import com.universalleads.modules.leads.domain.LeadSourceEntity;
import com.universalleads.modules.leads.domain.PipelineEntity;
import com.universalleads.modules.leads.domain.PipelineStageEntity;
import com.universalleads.modules.leads.infrastructure.LeadSourceRepository;
import com.universalleads.modules.leads.infrastructure.PipelineRepository;
import com.universalleads.modules.leads.infrastructure.PipelineStageRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class DefaultPipelineProvisioner {

    static final List<String> DEFAULT_SOURCE_NAMES = List.of(
            "Facebook Ads", "Instagram", "WhatsApp", "Google Ads", "LinkedIn",
            "IndiaMART", "Website", "Manual", "Bulk Import", "Referral", "Other");

    private final PipelineRepository pipelineRepository;
    private final PipelineStageRepository stageRepository;
    private final LeadSourceRepository sourceRepository;
    private final AuditService auditService;
    private final Clock clock;
    private final String pipelineName;
    private final List<String> stageNames;
    private final Set<String> closedStageNames;

    public DefaultPipelineProvisioner(
            PipelineRepository pipelineRepository,
            PipelineStageRepository stageRepository,
            LeadSourceRepository sourceRepository,
            AuditService auditService,
            Clock clock,
            @Value("${app.defaults.pipeline-name:Sales}") String pipelineName,
            @Value("${app.defaults.pipeline-stages:New,Contacted,1st Call Done,Prospect,Proposal Sent,RNR,Converted,Lost}") String stages,
            @Value("${app.defaults.pipeline-closed-stages:Converted,Lost}") String closedStages
    ) {
        this.pipelineRepository = pipelineRepository;
        this.stageRepository = stageRepository;
        this.sourceRepository = sourceRepository;
        this.auditService = auditService;
        this.clock = clock;
        this.pipelineName = pipelineName.trim();
        this.stageNames = parseList(stages);
        this.closedStageNames = parseList(closedStages).stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toSet());
    }

    @EventListener
    @Transactional
    public void onWorkspaceCreated(WorkspaceCreatedEvent event) {
        java.time.Instant now = clock.instant();
        seedDefaultSources(event.tenantId(), now);
        if (pipelineRepository.existsByTenantIdAndNameIgnoreCase(event.tenantId(), pipelineName)) {
            return;
        }
        PipelineEntity pipeline = pipelineRepository.save(new PipelineEntity(
                UUID.randomUUID(), event.tenantId(), pipelineName, "ACTIVE", now, now));
        int position = 1;
        for (String stageName : stageNames) {
            boolean closed = closedStageNames.contains(stageName.toLowerCase(Locale.ROOT));
            stageRepository.save(new PipelineStageEntity(
                    UUID.randomUUID(), event.tenantId(), pipeline.getId(), stageName, position++,
                    closed, null, stageTypeFor(stageName), now, now));
        }
        auditService.record(event.tenantId(), event.ownerUserId(), "PIPELINE_PROVISIONED", "PIPELINE",
                pipeline.getId(), null, Map.of("name", pipelineName, "stageCount", stageNames.size()), null);
    }

    private void seedDefaultSources(UUID tenantId, java.time.Instant now) {
        if (sourceRepository == null) {
            return;
        }
        for (String sourceName : DEFAULT_SOURCE_NAMES) {
            if (!sourceRepository.existsByTenantIdAndNameIgnoreCase(tenantId, sourceName)) {
                sourceRepository.save(new LeadSourceEntity(
                        UUID.randomUUID(), tenantId, sourceName, null, true, true, now, now));
            }
        }
    }

    private static String stageTypeFor(String stageName) {
        if ("converted".equalsIgnoreCase(stageName.trim())) {
            return "CONVERTED";
        }
        if ("lost".equalsIgnoreCase(stageName.trim())) {
            return "LOST";
        }
        return "OPEN";
    }

    private static List<String> parseList(String value) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(entry -> !entry.isEmpty())
                .forEach(values::add);
        if (values.isEmpty()) {
            values.add("New");
        }
        return List.copyOf(values);
    }
}
