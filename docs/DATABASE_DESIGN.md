# Database Design (v0.1 — Phase 0)

## 1. Principles

- PostgreSQL 16+ with Flyway versioned SQL migrations.
- UUID primary keys (`gen_random_uuid()`; enable `pgcrypto` where required).
- Every tenant-owned table has `tenant_id UUID NOT NULL` with FK to `tenants`.
- Composite FKs keep nested resources inside the same tenant, e.g. `(tenant_id, stage_id)` references `(tenant_id, id)`, not just `stage_id`.
- Common lead attributes are relational. Tenant-specific attributes use controlled custom-field definitions plus typed value tables. Arbitrary lead JSON is not the system of record.
- Timestamps are `timestamptz` stored in UTC. Timezone strings are IANA names (`Asia/Kolkata`).
- Soft delete via `deleted_at`; unique constraints use partial indexes where `deleted_at IS NULL`.
- Mutating transactional tables include `created_at`, `updated_at`, `created_by` and `updated_by` where actor context applies.
- Audit and outbox tables are append-only from the application's perspective.

## 2. ERD (Mermaid)

```mermaid
erDiagram
    TENANTS ||--o{ MEMBERSHIPS : has
    USERS ||--o{ MEMBERSHIPS : joins
    USERS ||--o{ SESSIONS : authenticates
    TENANTS ||--o{ SESSIONS : active_in
    TENANTS ||--o{ INVITATIONS : invites
    TENANTS ||--o{ PIPELINES : owns
    PIPELINES ||--o{ PIPELINE_STAGES : contains
    TENANTS ||--o{ LEAD_SOURCES : defines
    TENANTS ||--o{ TAGS : defines
    TENANTS ||--o{ LEADS : owns
    PIPELINES ||--o{ LEADS : groups
    PIPELINE_STAGES ||--o{ LEADS : current_stage
    LEADS ||--o{ LEAD_TAGS : tagged_by
    TAGS ||--o{ LEAD_TAGS : used_in
    TENANTS ||--o{ CUSTOM_FIELD_DEFINITIONS : defines
    CUSTOM_FIELD_DEFINITIONS ||--o{ CUSTOM_FIELD_OPTIONS : offers
    LEADS ||--o{ CUSTOM_FIELD_VALUES : has_values
    CUSTOM_FIELD_DEFINITIONS ||--o{ CUSTOM_FIELD_VALUES : typed_by
    CUSTOM_FIELD_OPTIONS ||--o{ CUSTOM_FIELD_VALUES : selected_as
    LEADS ||--o{ NOTES : has_notes
    LEADS ||--o{ ACTIVITIES : has_timeline
    LEADS ||--o{ TASKS : schedules
    TASKS ||--o{ TASK_REMINDERS : fires
    TENANTS ||--o{ TASKS : owns
    TENANTS ||--o{ NOTIFICATIONS : sends
    TENANTS ||--o{ NOTIFICATION_PREFERENCES : configures
    TENANTS ||--o{ AUDIT_EVENTS : records
    TENANTS ||--o{ OUTBOX_EVENTS : queues
    TENANTS ||--o{ DASHBOARD_LAYOUTS : configures
    TENANTS ||--o{ ATTACHMENTS : may_own

    TENANTS {
        uuid id PK
        citext name
        citext slug UK
        text timezone
        text locale
        text status
        timestamptz created_at
        timestamptz updated_at
    }
    USERS {
        uuid id PK
        citext email UK
        text full_name
        text password_hash
        text status
        text timezone
        timestamptz created_at
        timestamptz updated_at
    }
    MEMBERSHIPS {
        uuid id PK
        uuid tenant_id FK
        uuid user_id FK
        text role
        text status
        timestamptz created_at
        timestamptz updated_at
    }
    SESSIONS {
        uuid id PK
        uuid user_id FK
        uuid active_tenant_id FK
        bytea token_hash UK
        bytea csrf_hash
        timestamptz expires_at
        timestamptz revoked_at
        timestamptz last_used_at
    }
    PIPELINES {
        uuid id PK
        uuid tenant_id FK
        text name
        boolean is_default
        int position
        timestamptz deleted_at
    }
    PIPELINE_STAGES {
        uuid id PK
        uuid tenant_id FK
        uuid pipeline_id FK
        text name
        int position
        boolean is_closed
        text color
        timestamptz deleted_at
    }
    LEADS {
        uuid id PK
        uuid tenant_id FK
        uuid pipeline_id FK
        uuid stage_id FK
        uuid owner_user_id FK
        uuid source_id FK
        text name
        text phone_e164
        text email
        numeric budget_min_amount
        numeric budget_max_amount
        char currency
        text preferred_location
        int version
        timestamptz created_at
        timestamptz updated_at
        timestamptz deleted_at
    }
    CUSTOM_FIELD_DEFINITIONS {
        uuid id PK
        uuid tenant_id FK
        text field_key
        text label
        text field_type
        boolean is_required
        boolean is_active
        int position
        jsonb validation_rules
    }
    CUSTOM_FIELD_VALUES {
        uuid id PK
        uuid tenant_id FK
        uuid lead_id FK
        uuid field_definition_id FK
        uuid option_id FK
        text value_text
        numeric value_number
        numeric value_decimal
        boolean value_boolean
        date value_date
        timestamptz value_timestamp
    }
    TASKS {
        uuid id PK
        uuid tenant_id FK
        uuid lead_id FK
        uuid assignee_user_id FK
        text title
        text status
        text priority
        boolean all_day
        timestamptz due_at
        text due_timezone
        timestamptz completed_at
        timestamptz deleted_at
    }
    ACTIVITIES {
        uuid id PK
        uuid tenant_id FK
        uuid lead_id FK
        uuid actor_user_id FK
        text activity_type
        text summary
        jsonb metadata
        timestamptz created_at
    }
    AUDIT_EVENTS {
        uuid id PK
        uuid tenant_id FK
        uuid actor_user_id FK
        text action
        text entity_type
        uuid entity_id
        jsonb before_data
        jsonb after_data
        uuid correlation_id
        timestamptz created_at
    }
    OUTBOX_EVENTS {
        uuid id PK
        uuid tenant_id FK
        text event_type
        uuid aggregate_id
        jsonb payload
        text status
        int attempts
        timestamptz next_attempt_at
    }
```

`ATTACHMENTS` is shown for forward security design only; attachments are not implemented in core phases.

## 3. Table groups

### 3.1 Identity, tenancy and access

| Table | Purpose | Important constraints |
| --- | --- | --- |
| `tenants` | Workspace root: name, slug, timezone, locale, status. | Unique `slug` (`citext`); `timezone` validated against IANA list at service layer. |
| `users` | Global identity. Email unique case-insensitively. | `password_hash` never returned by API; `status` enum-like check. |
| `memberships` | User ↔ tenant with role and status. | `UNIQUE (tenant_id, user_id)`; role check in `OWNER,ADMIN,MANAGER,EMPLOYEE`; at least one active owner per tenant enforced in service + deferred constraint where practical. |
| `sessions` | Opaque session token hash, active tenant, CSRF hash, expiry/revocation. | Token hash unique; FK `(user_id, active_tenant_id)` validated against active membership on every request. |
| `invitations` | Tenant-scoped invite token hash, role, expiry, acceptance/revocation. | Unique active invite per `(tenant_id, email)`; token never stored plaintext. |

Role is per membership, not a global user attribute. A user can be Owner in one tenant and Employee in another.

### 3.2 Leads and pipeline configuration

| Table | Purpose | Important constraints |
| --- | --- | --- |
| `pipelines`, `pipeline_stages` | Tenant-configured pipeline and ordered stages. | `UNIQUE (tenant_id, name)`; `UNIQUE (pipeline_id, position)`; `is_closed` stage marks terminal state; preventing deletion of stages in use via FK restrict + query port. |
| `leads` | Generic lead core. | Composite FKs `(tenant_id, pipeline_id)`, `(tenant_id, stage_id)`, `(tenant_id, source_id)`; `(tenant_id, owner_user_id)` references memberships so only members can own leads; `version` for optimistic locking. |
| `lead_sources`, `tags`, `lead_tags` | Tenant-defined classification. | `UNIQUE (tenant_id, name)`; `lead_tags` PK `(tenant_id, lead_id, tag_id)` with composite FK to lead and tag. |
| `custom_field_definitions` | Tenant field config: key, label, type, required/active, validation rules, position. | `UNIQUE (tenant_id, field_key)`; `field_type` check; `validation_rules` JSONB has a fixed, validated shape — not arbitrary data. |
| `custom_field_options` | Options for SELECT/MULTISELECT. | Composite FK `(tenant_id, field_definition_id)`; `UNIQUE (field_definition_id, position)`. |
| `custom_field_values` | Typed values per lead/field. | Composite FKs; `UNIQUE (tenant_id, lead_id, field_definition_id)`; DB CHECK enforces exactly one applicable value column; service validates type/options/required rules. |

Supported custom field types: `TEXT`, `TEXTAREA`, `EMAIL`, `PHONE`, `URL`, `NUMBER`, `DECIMAL`, `CURRENCY`, `BOOLEAN`, `DATE`, `DATETIME`, `SELECT`, `MULTISELECT`. Multi-select uses one row per option with value column `option_id`; display order comes from options.

### 3.3 Activities, tasks, notifications

| Table | Purpose | Important constraints |
| --- | --- | --- |
| `notes` | Editable lead notes with author/history. | Composite FK to lead; soft delete; note edits create activity entries. |
| `activities` | Immutable timeline entries: NOTE_CREATED, STAGE_CHANGED, ASSIGNED, FIELD_CHANGED, IMPORTED, TASK_CREATED, etc. | Controlled `activity_type`; `metadata` JSONB for typed deltas only; append-only. |
| `tasks` | Follow-up tasks with nullable lead, assignee, due time/status/priority. | Composite FK to lead when present; assignee must be membership; `due_timezone` required when `due_at` set; status check. |
| `task_reminders` | Offset/channel schedule and delivery attempts. | Unique `(tenant_id, task_id, offset_minutes, channel)`; idempotent key per due instant. |
| `notifications` | In-app inbox with read state. | Recipient user must be tenant member; payload JSONB controlled. |
| `notification_preferences` | Per-user/tenant channel + event-type opt-in. | Unique `(tenant_id, user_id, channel, event_type)`. |
| `dashboard_layouts` | Tenant/user widget configuration. | Controlled JSONB layout; user-specific layout still tenant scoped. |

### 3.4 Audit, outbox and future attachments

| Table | Purpose | Important constraints |
| --- | --- | --- |
| `audit_events` | Append-only record of sensitive/important actions. | Tenant + actor + correlation ID; before/after JSONB redacted by serializer; no password/token values. |
| `outbox_events` | Transactional outbox for reliable async publication. | At-least-once publisher; unique processing key; attempts/backoff; tenant revalidated before delivery. |
| `attachments` (reserved) | Tenant-scoped file metadata/storage key. | Storage key namespaced by tenant; signed URLs expire; checksum and size required. Not implemented in core phases. |

## 4. Indexing plan

Initial indexes (validated with `EXPLAIN` during implementation):

- `leads (tenant_id, deleted_at, created_at DESC)` — default list.
- `leads (tenant_id, stage_id, deleted_at)` — pipeline board and stage filters.
- `leads (tenant_id, owner_user_id, deleted_at)` — my-leads view.
- `leads (tenant_id, source_id, deleted_at)`, `(tenant_id, status)` if status added.
- `lead_tags (tenant_id, tag_id, lead_id)`.
- `tasks (tenant_id, status, due_at)`, `(tenant_id, assignee_user_id, status, due_at)`.
- `activities (tenant_id, lead_id, created_at DESC)`.
- `audit_events (tenant_id, created_at DESC, entity_type)`.
- `custom_field_values (tenant_id, field_definition_id, value_text)` for filtered custom-field search; additional expression indexes added per tenant only when a validated need exists.
- `pg_trgm` indexes on `leads.name`, `leads.phone_e164` and `leads.email` for substring search. Migration must handle extension availability; fallback is bounded `ILIKE` until approved.

All indexes lead with `tenant_id` so tenant-scoped predicates remain selective.

## 5. Tenant scoping and RLS decision

Application-level scoping is mandatory: every repository query receives the active tenant ID from `TenantContext`; mutations use composite tenant keys; tests assert negative isolation.

PostgreSQL Row-Level Security is **not** enabled in initial migrations. It will be considered in Phase 5 if we can prove:

1. HikariCP/connection-pool integration sets `SET LOCAL app.current_tenant_id` inside each transaction.
2. The value is cleared/overwritten on checkout and cannot leak between requests.
3. Migrations, background jobs, admin maintenance and Flyway connections are handled explicitly.
4. Negative tests cover pooled connections, failed transactions and job contexts.

Until then, RLS is defense-in-depth only, never the sole control.

## 6. Time and currency

- All instants stored as `timestamptz` (UTC). JDBC/ORM configured with UTC session time zone.
- `due_at` is the absolute reminder instant computed from tenant/user timezone; `due_timezone` preserves the intended local zone for display/DST diagnosis.
- All-day follow-ups store a `date` plus tenant timezone semantics in service logic rather than ambiguous midnight UTC.
- Money uses `numeric(19,2)` with ISO currency code; default `INR`. Avoid floating point for amounts.
- Phone numbers stored as E.164 text with `+91` default; raw input may be retained only in import staging rows for error reporting and purged per retention policy.

## 7. Migration sequencing (planned)

| Migration | Contents |
| --- | --- |
| `V1__identity_tenancy.sql` | Extensions, `tenants`, `users`, `memberships`, `sessions`, `invitations`, base indexes/checks. |
| `V2__pipelines_leads.sql` | Pipelines/stages, sources, tags, leads, lead_tags, composite FKs, indexes. |
| `V3__custom_fields.sql` | Definitions, options, typed values, validation constraints. |
| `V4__activities_tasks.sql` | Notes, activities, tasks, reminders, notification tables/preferences. |
| `V5__audit_outbox.sql` | Audit events, outbox events, dashboard layouts. |
| `V6__search_indexes.sql` | Optional trigram indexes after extension availability is confirmed. |
| Future `Vn__attachments.sql` | Only if attachments are prioritized. |

Migrations are immutable once merged. Corrections are new forward migrations. Seed/reference demo data lives in a separate development profile/SQL location, never in production migrations.

## 8. Data integrity safeguards

- Optimistic locking (`version`) on leads, tasks and custom-field definitions to avoid lost updates.
- State transitions validated in domain services; forbidden transitions return 422 with a business error code.
- Soft-deleted records excluded by default query scopes; restore is explicit and audited.
- Assignment validates active membership and tenant match atomically.
- Stage deletion checks usage and closed-stage rules before removal.
- Import uses staging rows with row-level validation, then a single transaction per batch with a rollback-on-fatal-error option.
- Exports are generated from tenant-scoped queries and deleted/expired after configurable retention.
