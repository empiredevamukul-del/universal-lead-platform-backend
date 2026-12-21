-- CRM & marketing modules (Follow-ups, Clients, Performance/Social/Email marketing, Attendance).
-- Local-only additive migration; existing leads/pipelines are reused.

CREATE TABLE follow_ups (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    lead_id          uuid NOT NULL,
    subject          text NOT NULL DEFAULT '',
    type             text NOT NULL DEFAULT 'Call' CHECK (length(btrim(type)) BETWEEN 1 AND 40),
    assigned_user_id uuid,
    scheduled_at     timestamptz NOT NULL,
    status           text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'DONE', 'CANCELLED')),
    note             text,
    created_by       uuid REFERENCES users(id) ON DELETE SET NULL,
    completed_at     timestamptz,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_follow_ups_lead_tenant FOREIGN KEY (tenant_id, lead_id)
        REFERENCES leads(tenant_id, id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX ux_follow_ups_tenant_id ON follow_ups (tenant_id, id);
CREATE INDEX ix_follow_ups_tenant_scheduled ON follow_ups (tenant_id, scheduled_at);
CREATE INDEX ix_follow_ups_tenant_assigned ON follow_ups (tenant_id, assigned_user_id);
CREATE INDEX ix_follow_ups_lead ON follow_ups (lead_id);

-- Backfill one follow-up per lead that already has a next follow-up scheduled.
INSERT INTO follow_ups (tenant_id, lead_id, subject, type, assigned_user_id, scheduled_at, status, note, created_by, created_at, updated_at)
SELECT l.tenant_id, l.id,
       CASE WHEN l.follow_up_note IS NOT NULL AND btrim(l.follow_up_note) <> ''
            THEN l.follow_up_note
            ELSE 'Call with ' || l.name END,
       'Call', l.owner_id, l.next_followup_at,
       CASE WHEN l.next_followup_at < now() THEN 'PENDING' ELSE 'PENDING' END,
       l.follow_up_note, l.owner_id, l.updated_at, l.updated_at
FROM leads l
WHERE l.status = 'ACTIVE' AND l.next_followup_at IS NOT NULL;

CREATE TABLE clients (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id         uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    lead_id           uuid,
    name              text NOT NULL,
    email             text,
    phone             text,
    company           text,
    service           text,
    assigned_user_id  uuid,
    status            text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    converted_at      timestamptz NOT NULL DEFAULT now(),
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT clients_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 200)
);
CREATE UNIQUE INDEX ux_clients_tenant_id ON clients (tenant_id, id);
CREATE UNIQUE INDEX ux_clients_tenant_lead ON clients (tenant_id, lead_id) WHERE lead_id IS NOT NULL;
CREATE INDEX ix_clients_tenant_assigned ON clients (tenant_id, assigned_user_id);
CREATE INDEX ix_clients_tenant_converted ON clients (tenant_id, converted_at DESC);

CREATE TABLE marketing_entries (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    channel       text NOT NULL CHECK (channel IN ('META', 'LINKEDIN', 'GOOGLE_ADS')),
    entry_date    date NOT NULL,
    campaign_name text NOT NULL,
    daily_budget  numeric(14,2) NOT NULL DEFAULT 0,
    daily_spend   numeric(14,2) NOT NULL DEFAULT 0,
    impressions   bigint NOT NULL DEFAULT 0,
    clicks        bigint NOT NULL DEFAULT 0,
    leads         bigint NOT NULL DEFAULT 0,
    remark        text,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT marketing_entries_campaign_not_blank CHECK (length(btrim(campaign_name)) BETWEEN 1 AND 300)
);
CREATE UNIQUE INDEX ux_marketing_entries_tenant_id ON marketing_entries (tenant_id, id);
CREATE INDEX ix_marketing_entries_tenant_channel_date ON marketing_entries (tenant_id, channel, entry_date DESC);

CREATE TABLE social_posts (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id         uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    entry_date        date NOT NULL,
    post_type         text NOT NULL CHECK (post_type IN ('POST', 'REEL')),
    title             text NOT NULL,
    link              text,
    impressions       bigint NOT NULL DEFAULT 0,
    reach             bigint NOT NULL DEFAULT 0,
    likes             bigint NOT NULL DEFAULT 0,
    comments          bigint NOT NULL DEFAULT 0,
    shares            bigint NOT NULL DEFAULT 0,
    saves             bigint NOT NULL DEFAULT 0,
    messages_received bigint NOT NULL DEFAULT 0,
    remark            text,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT social_posts_title_not_blank CHECK (length(btrim(title)) BETWEEN 1 AND 500)
);
CREATE UNIQUE INDEX ux_social_posts_tenant_id ON social_posts (tenant_id, id);
CREATE INDEX ix_social_posts_tenant_date ON social_posts (tenant_id, entry_date DESC);

CREATE TABLE knowledge_entries (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    title      text NOT NULL,
    category   text NOT NULL DEFAULT 'General',
    content    text NOT NULL DEFAULT '',
    link       text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT knowledge_entries_title_not_blank CHECK (length(btrim(title)) BETWEEN 1 AND 300)
);
CREATE UNIQUE INDEX ux_knowledge_entries_tenant_id ON knowledge_entries (tenant_id, id);
CREATE INDEX ix_knowledge_entries_tenant_updated ON knowledge_entries (tenant_id, updated_at DESC);

CREATE TABLE email_contacts (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name          text NOT NULL,
    email         text NOT NULL,
    list_name     text NOT NULL DEFAULT 'General',
    campaign_name text,
    status        text NOT NULL DEFAULT 'SUBSCRIBED' CHECK (status IN ('SUBSCRIBED', 'UNSUBSCRIBED', 'BOUNCED')),
    last_sent_at  timestamptz,
    opens         integer NOT NULL DEFAULT 0,
    clicks        integer NOT NULL DEFAULT 0,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT email_contacts_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 200),
    CONSTRAINT email_contacts_email_not_blank CHECK (length(btrim(email)) BETWEEN 1 AND 320)
);
CREATE UNIQUE INDEX ux_email_contacts_tenant_id ON email_contacts (tenant_id, id);
CREATE UNIQUE INDEX ux_email_contacts_tenant_email ON email_contacts (tenant_id, lower(email));
CREATE INDEX ix_email_contacts_tenant_status ON email_contacts (tenant_id, status);
CREATE INDEX ix_email_contacts_tenant_created ON email_contacts (tenant_id, created_at DESC);

CREATE TABLE attendance_records (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id             uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    user_id               uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    month                 text NOT NULL CHECK (month ~ '^\d{4}-\d{2}$'),
    working_days          integer NOT NULL DEFAULT 0,
    leaves                integer NOT NULL DEFAULT 0,
    permission_days       integer NOT NULL DEFAULT 0,
    late_mark             integer NOT NULL DEFAULT 0,
    halfday               integer NOT NULL DEFAULT 0,
    deduct_days           numeric(10,2) NOT NULL DEFAULT 0,
    net_pay               numeric(14,2) NOT NULL DEFAULT 0,
    leave_carry_forward   numeric(10,2) NOT NULL DEFAULT 0,
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_at            timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_attendance_tenant_id ON attendance_records (tenant_id, id);
CREATE UNIQUE INDEX ux_attendance_tenant_user_month ON attendance_records (tenant_id, user_id, month);
CREATE INDEX ix_attendance_tenant_month ON attendance_records (tenant_id, month);
