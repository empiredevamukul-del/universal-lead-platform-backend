-- Identity, tenancy, membership, sessions, invitations and audit groundwork.
-- PostgreSQL 13+ provides gen_random_uuid() in pg_catalog.

CREATE TABLE tenants (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name        text NOT NULL,
    slug        text NOT NULL,
    timezone    text NOT NULL DEFAULT 'Asia/Kolkata',
    locale      text NOT NULL DEFAULT 'en-IN',
    status      text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT tenants_name_not_blank CHECK (length(btrim(name)) BETWEEN 2 AND 160),
    CONSTRAINT tenants_slug_format CHECK (slug ~ '^[a-z0-9][a-z0-9-]{1,62}$')
);

CREATE UNIQUE INDEX ux_tenants_slug_ci ON tenants (lower(slug));

CREATE TABLE users (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    email         text NOT NULL,
    full_name     text NOT NULL,
    password_hash text NOT NULL,
    status        text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'DISABLED')),
    timezone      text NOT NULL DEFAULT 'Asia/Kolkata',
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT users_email_shape CHECK (email = lower(btrim(email)) AND length(email) <= 254),
    CONSTRAINT users_full_name_not_blank CHECK (length(btrim(full_name)) BETWEEN 2 AND 160)
);

CREATE UNIQUE INDEX ux_users_email_ci ON users (lower(email));

CREATE TABLE memberships (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  uuid NOT NULL REFERENCES tenants(id) ON DELETE RESTRICT,
    user_id    uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    role       text NOT NULL CHECK (role IN ('OWNER', 'ADMIN', 'MANAGER', 'EMPLOYEE')),
    status     text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ux_memberships_tenant_user UNIQUE (tenant_id, user_id)
);

CREATE INDEX ix_memberships_user_status ON memberships (user_id, status);
CREATE INDEX ix_memberships_tenant_status ON memberships (tenant_id, status);

CREATE TABLE sessions (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    active_tenant_id uuid REFERENCES tenants(id) ON DELETE SET NULL,
    token_hash       varchar(64) NOT NULL UNIQUE,
    csrf_hash        varchar(64) NOT NULL,
    created_at       timestamptz NOT NULL DEFAULT now(),
    last_used_at     timestamptz NOT NULL DEFAULT now(),
    expires_at       timestamptz NOT NULL,
    revoked_at       timestamptz,
    CONSTRAINT sessions_token_hash_shape CHECK (token_hash ~ '^[a-f0-9]{64}$'),
    CONSTRAINT sessions_csrf_hash_shape CHECK (csrf_hash ~ '^[a-f0-9]{64}$'),
    CONSTRAINT sessions_expiry_after_creation CHECK (expires_at > created_at)
);

CREATE INDEX ix_sessions_user_active ON sessions (user_id, revoked_at, expires_at);
CREATE INDEX ix_sessions_tenant_active ON sessions (active_tenant_id, revoked_at);

CREATE TABLE invitations (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    email       text NOT NULL,
    role        text NOT NULL CHECK (role IN ('ADMIN', 'MANAGER', 'EMPLOYEE')),
    token_hash  varchar(64) NOT NULL UNIQUE,
    invited_by  uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at  timestamptz NOT NULL DEFAULT now(),
    expires_at  timestamptz NOT NULL,
    accepted_at timestamptz,
    revoked_at  timestamptz,
    CONSTRAINT invitations_email_shape CHECK (email = lower(btrim(email)) AND length(email) <= 254),
    CONSTRAINT invitations_token_hash_shape CHECK (token_hash ~ '^[a-f0-9]{64}$'),
    CONSTRAINT invitations_expiry_after_creation CHECK (expires_at > created_at)
);

CREATE UNIQUE INDEX ux_invitations_pending ON invitations (tenant_id, email)
    WHERE accepted_at IS NULL AND revoked_at IS NULL;
CREATE INDEX ix_invitations_token ON invitations (token_hash, accepted_at, revoked_at, expires_at);

CREATE TABLE audit_events (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid REFERENCES tenants(id) ON DELETE RESTRICT,
    actor_user_id  uuid REFERENCES users(id) ON DELETE SET NULL,
    action         text NOT NULL,
    entity_type    text NOT NULL,
    entity_id      uuid,
    before_data    jsonb,
    after_data     jsonb,
    correlation_id uuid,
    created_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT audit_event_action_not_blank CHECK (length(btrim(action)) BETWEEN 2 AND 120),
    CONSTRAINT audit_entity_type_not_blank CHECK (length(btrim(entity_type)) BETWEEN 2 AND 120)
);

CREATE INDEX ix_audit_events_tenant_created ON audit_events (tenant_id, created_at DESC);
CREATE INDEX ix_audit_events_entity ON audit_events (tenant_id, entity_type, entity_id, created_at DESC);
