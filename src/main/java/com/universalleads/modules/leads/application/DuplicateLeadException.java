package com.universalleads.modules.leads.application;

import java.util.UUID;

/** Thrown when manual lead creation matches an existing lead by phone or email (BRD FR-19/FR-42). */
public class DuplicateLeadException extends RuntimeException {

    private final UUID existingLeadId;
    private final String existingLeadName;
    private final UUID existingOwnerId;

    public DuplicateLeadException(UUID existingLeadId, String existingLeadName, UUID existingOwnerId) {
        super("A lead with the same phone number or email already exists: " + existingLeadName);
        this.existingLeadId = existingLeadId;
        this.existingLeadName = existingLeadName;
        this.existingOwnerId = existingOwnerId;
    }

    public UUID getExistingLeadId() { return existingLeadId; }
    public String getExistingLeadName() { return existingLeadName; }
    public UUID getExistingOwnerId() { return existingOwnerId; }
}
