-- BRD Lead Management All Leads (08 Dec 2026): sources, campaigns, statuses-as-stage-types,
-- round-robin assignment rules, bulk import/export jobs, integrations and webhook ingestion.
-- Existing Phase 2A pipelines/stages are reused as lead statuses (stage_type distinguishes
-- OPEN / CONVERTED / LOST) so tenant-scoped stage history keeps working.

ALTER TABLE memberships
    ADD COLUMN on_leave    boolean NOT NULL DEFAULT false,
    ADD COLUMN checked_in  boolean NOT NULL DEFAULT true;

ALTER TABLE pipeline_stages
    ADD COLUMN stage_type text NOT NULL DEFAULT 'OPEN'
        CHECK (stage_type IN ('OPEN', 'CONVERTED', 'LOST'));

UPDATE pipeline_stages SET stage_type = 'CONVERTED' WHERE lower(name) = 'converted';
UPDATE pipeline_stages SET stage_type = 'LOST'      WHERE lower(name) = 'lost';

CREATE TABLE lead_sources (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name       text NOT NULL,
    icon       text,
    active     boolean NOT NULL DEFAULT true,
    is_system  boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT lead_sources_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 100)
);
CREATE UNIQUE INDEX ux_lead_sources_tenant_id ON lead_sources (tenant_id, id);
CREATE UNIQUE INDEX ux_lead_sources_tenant_name ON lead_sources (tenant_id, lower(name));

-- Seed the BRD default sources for every existing workspace.
INSERT INTO lead_sources (tenant_id, name, is_system)
SELECT t.id, s.name, true
FROM tenants t
CROSS JOIN (VALUES
    ('Facebook Ads'), ('Instagram'), ('WhatsApp'), ('Google Ads'), ('LinkedIn'),
    ('IndiaMART'), ('Website'), ('Manual'), ('Bulk Import'), ('Referral'), ('Other')
) AS s(name)
WHERE NOT EXISTS (
    SELECT 1 FROM lead_sources x
    WHERE x.tenant_id = t.id AND lower(x.name) = lower(s.name)
);

CREATE TABLE campaigns (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    source_id   uuid NOT NULL,
    name        text NOT NULL,
    external_id text,
    active      boolean NOT NULL DEFAULT true,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT campaigns_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 300),
    CONSTRAINT fk_campaigns_source_tenant FOREIGN KEY (tenant_id, source_id)
        REFERENCES lead_sources(tenant_id, id) ON DELETE RESTRICT
);
CREATE UNIQUE INDEX ux_campaigns_tenant_id ON campaigns (tenant_id, id);
CREATE UNIQUE INDEX ux_campaigns_tenant_source_name ON campaigns (tenant_id, source_id, lower(name));
CREATE INDEX ix_campaigns_tenant_source ON campaigns (tenant_id, source_id);

CREATE TABLE import_batches (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    file_name     text NOT NULL,
    uploaded_by   uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    status        text NOT NULL DEFAULT 'UPLOADED'
                  CHECK (status IN ('UPLOADED', 'IMPORTING', 'COMPLETED', 'FAILED')),
    total_rows    integer NOT NULL DEFAULT 0,
    valid_rows    integer NOT NULL DEFAULT 0,
    error_rows    integer NOT NULL DEFAULT 0,
    duplicate_rows integer NOT NULL DEFAULT 0,
    imported_rows integer NOT NULL DEFAULT 0,
    updated_rows  integer NOT NULL DEFAULT 0,
    skipped_rows  integer NOT NULL DEFAULT 0,
    failed_rows   integer NOT NULL DEFAULT 0,
    assign_mode   text,
    payload_json  text NOT NULL DEFAULT '[]',
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_import_batches_tenant_id ON import_batches (tenant_id, id);

CREATE TABLE assignment_rules (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id             uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name                  text NOT NULL,
    priority              integer NOT NULL DEFAULT 100,
    is_default            boolean NOT NULL DEFAULT false,
    active                boolean NOT NULL DEFAULT true,
    source_id             uuid,
    campaign_id           uuid,
    require_checked_in    boolean NOT NULL DEFAULT false,
    within_working_hours  boolean NOT NULL DEFAULT false,
    max_untouched         integer,
    skip_on_leave         boolean NOT NULL DEFAULT true,
    fallback_mode         text NOT NULL DEFAULT 'UNASSIGNED'
                          CHECK (fallback_mode IN ('UNASSIGNED', 'MANAGER')),
    fallback_user_id      uuid,
    last_user_id          uuid,
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_at            timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT assignment_rules_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 120),
    CONSTRAINT assignment_rules_max_untouched_non_negative
        CHECK (max_untouched IS NULL OR max_untouched >= 0),
    CONSTRAINT fk_assignment_rules_source_tenant FOREIGN KEY (tenant_id, source_id)
        REFERENCES lead_sources(tenant_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_assignment_rules_campaign_tenant FOREIGN KEY (tenant_id, campaign_id)
        REFERENCES campaigns(tenant_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_assignment_rules_fallback_membership FOREIGN KEY (tenant_id, fallback_user_id)
        REFERENCES memberships(tenant_id, user_id) ON DELETE RESTRICT
);
CREATE UNIQUE INDEX ux_assignment_rules_tenant_id ON assignment_rules (tenant_id, id);
CREATE UNIQUE INDEX ux_assignment_rules_one_default ON assignment_rules (tenant_id) WHERE is_default;
CREATE INDEX ix_assignment_rules_tenant_priority ON assignment_rules (tenant_id, active, priority, created_at);

CREATE TABLE assignment_rule_members (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    rule_id    uuid NOT NULL,
    user_id    uuid NOT NULL,
    position   integer NOT NULL CHECK (position > 0),
    weight     integer NOT NULL DEFAULT 1 CHECK (weight BETWEEN 1 AND 10),
    active     boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_assignment_rule_members_rule_tenant FOREIGN KEY (tenant_id, rule_id)
        REFERENCES assignment_rules(tenant_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_assignment_rule_members_membership FOREIGN KEY (tenant_id, user_id)
        REFERENCES memberships(tenant_id, user_id) ON DELETE RESTRICT
);
CREATE UNIQUE INDEX ux_assignment_rule_members_rule_user ON assignment_rule_members (rule_id, user_id);
CREATE INDEX ix_assignment_rule_members_rule_position ON assignment_rule_members (rule_id, position);

CREATE TABLE export_jobs (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    requested_by uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    status      text NOT NULL DEFAULT 'PENDING'
                CHECK (status IN ('PENDING', 'RUNNING', 'COMPLETED', 'FAILED')),
    row_count   integer NOT NULL DEFAULT 0,
    file_path   text,
    error       text,
    filters_json text,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_export_jobs_tenant_id ON export_jobs (tenant_id, id);

CREATE TABLE lead_integrations (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    provider         text NOT NULL,
    source_id        uuid,
    secret_hash      text,
    last_received_at timestamptz,
    created_by       uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_lead_integrations_source_tenant FOREIGN KEY (tenant_id, source_id)
        REFERENCES lead_sources(tenant_id, id) ON DELETE RESTRICT
);
CREATE UNIQUE INDEX ux_lead_integrations_tenant_provider ON lead_integrations (tenant_id, provider);
CREATE UNIQUE INDEX ux_lead_integrations_tenant_id ON lead_integrations (tenant_id, id);

CREATE TABLE webhook_events (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    provider    text NOT NULL,
    external_ref text,
    raw_payload text NOT NULL DEFAULT '{}',
    status      text NOT NULL CHECK (status IN ('RECEIVED', 'CREATED', 'DUPLICATE', 'FAILED')),
    lead_id     uuid,
    error       text,
    created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_webhook_events_tenant_id ON webhook_events (tenant_id, id);
CREATE UNIQUE INDEX ux_webhook_events_idempotency
    ON webhook_events (tenant_id, provider, external_ref) WHERE external_ref IS NOT NULL;
CREATE INDEX ix_webhook_events_tenant_provider_created
    ON webhook_events (tenant_id, provider, created_at DESC);

ALTER TABLE leads
    ADD COLUMN company              text,
    ADD COLUMN source_id            uuid,
    ADD COLUMN campaign_id          uuid,
    ADD COLUMN external_ref         text,
    ADD COLUMN form_answers         jsonb NOT NULL DEFAULT '{}'::jsonb,
    ADD COLUMN priority             text NOT NULL DEFAULT 'MEDIUM'
                                    CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    ADD COLUMN assigned_at          timestamptz,
    ADD COLUMN assignment_rule_id   uuid,
    ADD COLUMN next_followup_at     timestamptz,
    ADD COLUMN follow_up_note       text,
    ADD COLUMN last_activity_at     timestamptz,
    ADD COLUMN converted_at         timestamptz,
    ADD COLUMN lost_reason          text,
    ADD COLUMN duplicate_of_id      uuid,
    ADD COLUMN import_batch_id      uuid,
    ADD COLUMN site                 text,
    ADD CONSTRAINT fk_leads_source_tenant FOREIGN KEY (tenant_id, source_id)
        REFERENCES lead_sources(tenant_id, id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_leads_campaign_tenant FOREIGN KEY (tenant_id, campaign_id)
        REFERENCES campaigns(tenant_id, id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_leads_assignment_rule_tenant FOREIGN KEY (tenant_id, assignment_rule_id)
        REFERENCES assignment_rules(tenant_id, id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_leads_import_batch_tenant FOREIGN KEY (tenant_id, import_batch_id)
        REFERENCES import_batches(tenant_id, id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_leads_duplicate_of_tenant FOREIGN KEY (tenant_id, duplicate_of_id)
        REFERENCES leads(tenant_id, id) ON DELETE SET NULL;

CREATE INDEX ix_leads_tenant_phone ON leads (tenant_id, phone) WHERE status = 'ACTIVE';
CREATE INDEX ix_leads_tenant_email_lower ON leads (tenant_id, lower(email)) WHERE status = 'ACTIVE' AND email IS NOT NULL;
CREATE INDEX ix_leads_tenant_source ON leads (tenant_id, source_id) WHERE status = 'ACTIVE';
CREATE INDEX ix_leads_tenant_campaign ON leads (tenant_id, campaign_id) WHERE status = 'ACTIVE';
CREATE INDEX ix_leads_tenant_followup ON leads (tenant_id, next_followup_at) WHERE status = 'ACTIVE';
CREATE INDEX ix_leads_tenant_last_activity ON leads (tenant_id, last_activity_at) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX ux_leads_tenant_source_external
    ON leads (tenant_id, source_id, external_ref)
    WHERE external_ref IS NOT NULL AND status = 'ACTIVE';

ALTER TABLE lead_activities ADD COLUMN message text;

-- Untouched = assigned with no call / note / status change / follow-up since creation.
UPDATE leads l
SET last_activity_at = (
    SELECT max(a.created_at) FROM lead_activities a
    WHERE a.tenant_id = l.tenant_id AND a.lead_id = l.id
      AND a.action NOT IN ('LEAD_CREATED', 'LEAD_ASSIGNED', 'LEAD_AUTO_ASSIGNED')
)
WHERE l.status = 'ACTIVE' AND l.owner_id IS NOT NULL;
