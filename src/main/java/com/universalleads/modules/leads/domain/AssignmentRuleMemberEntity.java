package com.universalleads.modules.leads.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assignment_rule_members")
public class AssignmentRuleMemberEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "rule_id", nullable = false)
    private UUID ruleId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "weight", nullable = false)
    private int weight;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AssignmentRuleMemberEntity() {
    }

    public AssignmentRuleMemberEntity(UUID id, UUID tenantId, UUID ruleId, UUID userId, int position,
                                      int weight, boolean active, Instant createdAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.ruleId = ruleId;
        this.userId = userId;
        this.position = position;
        this.weight = weight;
        this.active = active;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getRuleId() { return ruleId; }
    public UUID getUserId() { return userId; }
    public int getPosition() { return position; }
    public int getWeight() { return weight; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}
