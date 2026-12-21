package com.universalleads.modules.leads.api.event;

import java.util.UUID;

/** Domain events consumed by automations (e.g. WhatsApp engine) after transaction commit. */
public final class LeadAutomationEvents {

    private LeadAutomationEvents() {
    }

    public record LeadCreated(UUID tenantId, UUID leadId, UUID actorId) {
    }

    public record LeadStatusChanged(UUID tenantId, UUID leadId, UUID actorId, String fromStage, String toStage) {
    }

    public record FollowUpCreated(UUID tenantId, UUID leadId, UUID followUpId, UUID actorId) {
    }
}
