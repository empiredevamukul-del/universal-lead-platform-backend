package com.universalleads.modules.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sessions")
public class SessionEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "active_tenant_id")
    private UUID activeTenantId;

    @Column(name = "token_hash", nullable = false, unique = true)
    private String tokenHash;

    @Column(name = "csrf_hash", nullable = false)
    private String csrfHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_used_at", nullable = false)
    private Instant lastUsedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected SessionEntity() {
    }

    public SessionEntity(UUID id, UUID userId, UUID activeTenantId, String tokenHash, String csrfHash,
                         Instant createdAt, Instant lastUsedAt, Instant expiresAt) {
        this.id = id;
        this.userId = userId;
        this.activeTenantId = activeTenantId;
        this.tokenHash = tokenHash;
        this.csrfHash = csrfHash;
        this.createdAt = createdAt;
        this.lastUsedAt = lastUsedAt;
        this.expiresAt = expiresAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getActiveTenantId() {
        return activeTenantId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public String getCsrfHash() {
        return csrfHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public boolean isValid(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }

    public void rotate(String newTokenHash, String newCsrfHash, UUID activeTenantId, Instant now, Instant expiresAt) {
        this.tokenHash = newTokenHash;
        this.csrfHash = newCsrfHash;
        this.activeTenantId = activeTenantId;
        this.lastUsedAt = now;
        this.expiresAt = expiresAt;
    }

    public void revoke(Instant now) {
        this.revokedAt = now;
    }
}
