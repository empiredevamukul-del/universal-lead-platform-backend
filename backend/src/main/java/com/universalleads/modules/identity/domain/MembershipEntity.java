package com.universalleads.modules.identity.domain;

import com.universalleads.modules.identity.domain.DomainEnums.MembershipRole;
import com.universalleads.modules.identity.domain.DomainEnums.MembershipStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "memberships")
public class MembershipEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private MembershipRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MembershipStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "on_leave", nullable = false)
    private boolean onLeave;

    @Column(name = "checked_in", nullable = false)
    private boolean checkedIn;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MembershipEntity() {
    }

    public MembershipEntity(UUID id, UUID tenantId, UUID userId, MembershipRole role, MembershipStatus status,
                            Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.userId = userId;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.onLeave = false;
        this.checkedIn = true;
    }

    public MembershipEntity(UUID id, UUID tenantId, UUID userId, MembershipRole role, MembershipStatus status,
                            boolean onLeave, boolean checkedIn, Instant createdAt, Instant updatedAt) {
        this(id, tenantId, userId, role, status, createdAt, updatedAt);
        this.onLeave = onLeave;
        this.checkedIn = checkedIn;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getUserId() {
        return userId;
    }

    public MembershipRole getRole() {
        return role;
    }

    public MembershipStatus getStatus() {
        return status;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public boolean isOnLeave() { return onLeave; }
    public boolean isCheckedIn() { return checkedIn; }

    public void setAvailability(Boolean onLeave, Boolean checkedIn, Instant now) {
        if (onLeave != null) {
            this.onLeave = onLeave;
        }
        if (checkedIn != null) {
            this.checkedIn = checkedIn;
        }
        this.updatedAt = now;
    }

    public void changeRole(MembershipRole role, Instant now) {
        this.role = role;
        this.updatedAt = now;
    }

    public void deactivate(Instant now) {
        this.status = MembershipStatus.INACTIVE;
        this.updatedAt = now;
    }
}
