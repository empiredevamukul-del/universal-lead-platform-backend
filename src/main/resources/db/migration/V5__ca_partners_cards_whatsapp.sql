-- CA partners, visiting cards and WhatsApp (settings, inbox, templates, automations).
-- Local-only additive migration. WhatsApp runs in sandbox mode until Meta credentials are saved.

CREATE TABLE ca_partners (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name           text NOT NULL,
    firm_name      text,
    email          text,
    phone          text,
    city           text,
    specialization text,
    icai_number    text,
    status         text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PROSPECT', 'INACTIVE')),
    notes          text,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT ca_partners_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 200)
);
CREATE UNIQUE INDEX ux_ca_partners_tenant_id ON ca_partners (tenant_id, id);
CREATE INDEX ix_ca_partners_tenant_status ON ca_partners (tenant_id, status);

CREATE TABLE ca_commissions (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    partner_id  uuid NOT NULL,
    lead_id     uuid,
    client_name text NOT NULL,
    entry_date  date NOT NULL,
    amount      numeric(14,2) NOT NULL DEFAULT 0,
    status      text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PAID')),
    remark      text,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_ca_commissions_partner_tenant FOREIGN KEY (tenant_id, partner_id)
        REFERENCES ca_partners(tenant_id, id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX ux_ca_commissions_tenant_id ON ca_commissions (tenant_id, id);
CREATE INDEX ix_ca_commissions_partner ON ca_commissions (tenant_id, partner_id, entry_date DESC);

ALTER TABLE leads
    ADD COLUMN referred_by_partner_id uuid,
    ADD CONSTRAINT fk_leads_ca_partner_tenant FOREIGN KEY (tenant_id, referred_by_partner_id)
        REFERENCES ca_partners(tenant_id, id) ON DELETE SET NULL;
CREATE INDEX ix_leads_tenant_referred_by ON leads (tenant_id, referred_by_partner_id);

CREATE TABLE visiting_cards (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    user_id        uuid REFERENCES users(id) ON DELETE SET NULL,
    slug           text NOT NULL,
    name           text NOT NULL,
    designation    text,
    company        text NOT NULL DEFAULT 'Ofin Legal' CHECK (company IN ('Ofin Legal', 'Ofin Global')),
    phone          text,
    whatsapp_number text,
    email          text,
    website        text,
    office_address text,
    linkedin_url   text,
    photo_data     text,
    theme          text NOT NULL DEFAULT 'classic' CHECK (theme IN ('classic', 'modern', 'minimal')),
    active         boolean NOT NULL DEFAULT true,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT visiting_cards_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 200)
);
CREATE UNIQUE INDEX ux_visiting_cards_tenant_id ON visiting_cards (tenant_id, id);
CREATE UNIQUE INDEX ux_visiting_cards_tenant_slug ON visiting_cards (tenant_id, slug);
CREATE UNIQUE INDEX ux_visiting_cards_slug_global ON visiting_cards (slug);
CREATE INDEX ix_visiting_cards_tenant_active ON visiting_cards (tenant_id, active);

CREATE TABLE whatsapp_settings (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id             uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    phone_number_id       text,
    waba_id               text,
    access_token          text,
    webhook_verify_token  text,
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_at            timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_whatsapp_settings_tenant_id ON whatsapp_settings (tenant_id, id);
CREATE UNIQUE INDEX ux_whatsapp_settings_tenant ON whatsapp_settings (tenant_id);
CREATE UNIQUE INDEX ux_whatsapp_settings_phone_number_id ON whatsapp_settings (phone_number_id) WHERE phone_number_id IS NOT NULL;

CREATE TABLE whatsapp_contacts (
    id                        uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id                 uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    phone                     text NOT NULL,
    display_name              text,
    lead_id                   uuid,
    assigned_user_id          uuid,
    do_not_contact            boolean NOT NULL DEFAULT false,
    tags                      text NOT NULL DEFAULT '',
    last_customer_message_at  timestamptz,
    last_message_at           timestamptz,
    unread_count              integer NOT NULL DEFAULT 0,
    created_at                timestamptz NOT NULL DEFAULT now(),
    updated_at                timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_whatsapp_contacts_lead_tenant FOREIGN KEY (tenant_id, lead_id)
        REFERENCES leads(tenant_id, id) ON DELETE SET NULL
);
CREATE UNIQUE INDEX ux_whatsapp_contacts_tenant_id ON whatsapp_contacts (tenant_id, id);
CREATE UNIQUE INDEX ux_whatsapp_contacts_tenant_phone ON whatsapp_contacts (tenant_id, phone);
CREATE INDEX ix_whatsapp_contacts_tenant_last ON whatsapp_contacts (tenant_id, last_message_at DESC);

CREATE TABLE whatsapp_messages (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    contact_id     uuid NOT NULL,
    direction      text NOT NULL CHECK (direction IN ('IN', 'OUT')),
    body           text NOT NULL DEFAULT '',
    media_type     text NOT NULL DEFAULT 'TEXT' CHECK (media_type IN ('TEXT', 'IMAGE', 'DOCUMENT', 'AUDIO', 'TEMPLATE')),
    media_url      text,
    media_name     text,
    wa_message_id  text,
    status         text NOT NULL DEFAULT 'RECEIVED' CHECK (status IN ('RECEIVED', 'SENT', 'DELIVERED', 'READ', 'FAILED')),
    send_error     text,
    created_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_whatsapp_messages_contact_tenant FOREIGN KEY (tenant_id, contact_id)
        REFERENCES whatsapp_contacts(tenant_id, id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX ux_whatsapp_messages_tenant_id ON whatsapp_messages (tenant_id, id);
CREATE INDEX ix_whatsapp_messages_contact_created ON whatsapp_messages (tenant_id, contact_id, created_at ASC);

CREATE TABLE whatsapp_templates (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name       text NOT NULL,
    category   text NOT NULL DEFAULT 'Utility' CHECK (category IN ('Marketing', 'Utility')),
    language   text NOT NULL DEFAULT 'en',
    body       text NOT NULL DEFAULT '',
    status     text NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'PENDING', 'APPROVED', 'REJECTED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT whatsapp_templates_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 100)
);
CREATE UNIQUE INDEX ux_whatsapp_templates_tenant_id ON whatsapp_templates (tenant_id, id);
CREATE UNIQUE INDEX ux_whatsapp_templates_tenant_name ON whatsapp_templates (tenant_id, lower(name));

CREATE TABLE whatsapp_quick_replies (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    title      text NOT NULL,
    text       text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_whatsapp_quick_replies_tenant_id ON whatsapp_quick_replies (tenant_id, id);

CREATE TABLE whatsapp_automations (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id         uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name              text NOT NULL,
    trigger_type      text NOT NULL,
    trigger_config    text NOT NULL DEFAULT '{}',
    conditions_json   text NOT NULL DEFAULT '{}',
    actions_json      text NOT NULL DEFAULT '[]',
    active            boolean NOT NULL DEFAULT false,
    runs_count        integer NOT NULL DEFAULT 0,
    last_run_at       timestamptz,
    created_by        uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT whatsapp_automations_name_not_blank CHECK (length(btrim(name)) BETWEEN 1 AND 160)
);
CREATE UNIQUE INDEX ux_whatsapp_automations_tenant_id ON whatsapp_automations (tenant_id, id);
CREATE INDEX ix_whatsapp_automations_tenant_active ON whatsapp_automations (tenant_id, active, trigger_type);

CREATE TABLE whatsapp_automation_runs (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    automation_id  uuid NOT NULL,
    automation_name text NOT NULL DEFAULT '',
    lead_id        uuid,
    contact_id     uuid,
    trigger_event  text NOT NULL DEFAULT '',
    status         text NOT NULL DEFAULT 'SUCCESS' CHECK (status IN ('SUCCESS', 'FAILED')),
    error          text,
    started_at     timestamptz NOT NULL DEFAULT now(),
    finished_at    timestamptz
);
CREATE UNIQUE INDEX ux_whatsapp_automation_runs_tenant_id ON whatsapp_automation_runs (tenant_id, id);
CREATE INDEX ix_whatsapp_automation_runs_tenant_started ON whatsapp_automation_runs (tenant_id, started_at DESC);
CREATE INDEX ix_whatsapp_automation_runs_lead ON whatsapp_automation_runs (tenant_id, lead_id, started_at DESC);

-- Seed a sandbox-friendly welcome template and two OFF example automations per workspace.
INSERT INTO whatsapp_templates (tenant_id, name, category, language, body, status)
SELECT t.id, 'welcome_message', 'Utility', 'en',
       'Hi {{1}}, thanks for contacting {{2}}. Our team will reply shortly.', 'APPROVED'
FROM tenants t
WHERE NOT EXISTS (
    SELECT 1 FROM whatsapp_templates x WHERE x.tenant_id = t.id AND lower(x.name) = 'welcome_message'
);

INSERT INTO whatsapp_automations (tenant_id, name, trigger_type, trigger_config, conditions_json, actions_json, active)
SELECT t.id, 'Welcome message on new WhatsApp lead', 'NEW_LEAD_CREATED', '{}', '{}',
       '[{"type":"SEND_TEMPLATE","templateName":"welcome_message","parameters":["{{lead_name}}","{{company}}"],"delayMinutes":0}]', false
FROM tenants t
WHERE NOT EXISTS (
    SELECT 1 FROM whatsapp_automations x WHERE x.tenant_id = t.id AND x.name = 'Welcome message on new WhatsApp lead'
);

INSERT INTO whatsapp_automations (tenant_id, name, trigger_type, trigger_config, conditions_json, actions_json, active)
SELECT t.id, 'Follow-up missed reminder to assignee', 'FOLLOWUP_MISSED', '{}', '{}',
       '[{"type":"NOTIFY_ASSIGNEE","delayMinutes":0}]', false
FROM tenants t
WHERE NOT EXISTS (
    SELECT 1 FROM whatsapp_automations x WHERE x.tenant_id = t.id AND x.name = 'Follow-up missed reminder to assignee'
);
