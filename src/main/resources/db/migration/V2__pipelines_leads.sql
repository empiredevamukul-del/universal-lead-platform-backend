-- Tenant-configurable pipelines and the generic lead lifecycle.
-- No vertical-specific fields are defined here; real-estate attributes remain custom fields.

CREATE TABLE pipelines (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name       text NOT NULL,
    status     text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pipelines_name_not_blank CHECK (length(btrim(name)) BETWEEN 2 AND 120)
);

CREATE UNIQUE INDEX ux_pipelines_tenant_name ON pipelines (tenant_id, lower(name));
CREATE UNIQUE INDEX ux_pipelines_tenant_id ON pipelines (tenant_id, id);

CREATE TABLE pipeline_stages (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    pipeline_id uuid NOT NULL REFERENCES pipelines(id) ON DELETE CASCADE,
    name        text NOT NULL,
    position    integer NOT NULL CHECK (position > 0),
    is_closed   boolean NOT NULL DEFAULT false,
    color       varchar(7),
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pipeline_stages_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 80),
    CONSTRAINT pipeline_stages_color_shape CHECK (color IS NULL OR color ~ '^#[0-9A-Fa-f]{6}$')
);

CREATE UNIQUE INDEX ux_pipeline_stages_pipeline_position ON pipeline_stages (pipeline_id, position);
CREATE UNIQUE INDEX ux_pipeline_stages_pipeline_name ON pipeline_stages (pipeline_id, lower(name));
CREATE UNIQUE INDEX ux_pipeline_stages_tenant_id ON pipeline_stages (tenant_id, id);

CREATE TABLE leads (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id         uuid NOT NULL REFERENCES tenants(id) ON DELETE RESTRICT,
    pipeline_id       uuid NOT NULL,
    stage_id          uuid NOT NULL,
    owner_id          uuid,
    name              text NOT NULL,
    phone             varchar(40),
    email             varchar(254),
    budget_min        numeric(14,2),
    budget_max        numeric(14,2),
    currency          varchar(3) NOT NULL DEFAULT 'INR',
    preferred_location text,
    status            text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'DELETED')),
    created_by        uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now(),
    deleted_at        timestamptz,
    CONSTRAINT leads_name_not_blank CHECK (length(btrim(name)) BETWEEN 2 AND 200),
    CONSTRAINT leads_email_shape CHECK (email IS NULL OR length(email) <= 254),
    CONSTRAINT leads_budget_non_negative CHECK (budget_min IS NULL OR budget_min >= 0),
    CONSTRAINT leads_budget_range CHECK (budget_max IS NULL OR budget_min IS NULL OR budget_max >= budget_min),
    CONSTRAINT leads_currency_shape CHECK (currency ~ '^[A-Z]{3}$'),
    CONSTRAINT leads_deleted_at_consistent CHECK ((status = 'DELETED') = (deleted_at IS NOT NULL)),
    CONSTRAINT fk_leads_pipeline_tenant FOREIGN KEY (tenant_id, pipeline_id)
        REFERENCES pipelines(tenant_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_leads_stage_tenant FOREIGN KEY (tenant_id, stage_id)
        REFERENCES pipeline_stages(tenant_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_leads_owner_membership FOREIGN KEY (tenant_id, owner_id)
        REFERENCES memberships(tenant_id, user_id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX ux_leads_tenant_id ON leads (tenant_id, id);
CREATE INDEX ix_leads_tenant_status_created ON leads (tenant_id, status, created_at DESC);
CREATE INDEX ix_leads_tenant_stage ON leads (tenant_id, stage_id);
CREATE INDEX ix_leads_tenant_owner ON leads (tenant_id, owner_id);
CREATE INDEX ix_leads_tenant_name ON leads (tenant_id, lower(name));

CREATE TABLE lead_activities (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants(id) ON DELETE RESTRICT,
    lead_id        uuid NOT NULL,
    actor_user_id  uuid REFERENCES users(id) ON DELETE SET NULL,
    action         text NOT NULL,
    before_data    jsonb,
    after_data     jsonb,
    correlation_id uuid,
    created_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT lead_activities_action_not_blank CHECK (length(btrim(action)) BETWEEN 2 AND 120),
    CONSTRAINT fk_lead_activities_lead_tenant FOREIGN KEY (tenant_id, lead_id)
        REFERENCES leads(tenant_id, id) ON DELETE CASCADE
);

CREATE INDEX ix_lead_activities_lead_created ON lead_activities (tenant_id, lead_id, created_at DESC);
