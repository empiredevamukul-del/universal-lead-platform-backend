package com.universalleads.modules.leads.application;

import com.universalleads.modules.leads.domain.LeadEntity;
import com.universalleads.modules.leads.infrastructure.LeadRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * FR-52: unassigned leads are retried every 5 minutes so a lead whose pool was
 * fully ineligible gets assigned once someone becomes eligible again.
 */
@Component
public class AssignmentRetryJob {

    private static final Logger log = LoggerFactory.getLogger(AssignmentRetryJob.class);

    private final LeadRepository leadRepository;
    private final AssignmentService assignmentService;

    public AssignmentRetryJob(LeadRepository leadRepository, AssignmentService assignmentService) {
        this.leadRepository = leadRepository;
        this.assignmentService = assignmentService;
    }

    @Scheduled(fixedDelayString = "${app.assignment.retry-delay-ms:300000}")
    public void retryUnassignedLeads() {
        List<LeadEntity> unassigned;
        try {
            unassigned = leadRepository.findByStatusAndOwnerIdIsNullOrderByCreatedAtAsc("ACTIVE");
        } catch (RuntimeException ex) {
            log.warn("Assignment retry scan failed: {}", ex.getMessage());
            return;
        }
        if (unassigned == null) {
            return;
        }
        for (LeadEntity lead : unassigned.stream().limit(500).toList()) {
            try {
                assignmentService.tryAssign(lead.getTenantId(), lead, lead.getCreatedBy());
            } catch (RuntimeException ex) {
                log.warn("Assignment retry failed for lead {}: {}", lead.getId(), ex.getMessage());
            }
        }
    }
}
