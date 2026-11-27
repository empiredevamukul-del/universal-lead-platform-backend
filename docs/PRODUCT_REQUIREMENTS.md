# Product Requirements (v0.1 — Phase 0)

## 1. Product vision

A configurable, India-first SaaS workspace where businesses capture leads from multiple channels, organize them through tenant-defined pipelines, assign ownership, track activity and follow-ups, and convert leads with auditable history. The platform serves many verticals through tenant configuration and optional extensions; it is not a real-estate-only CRM.

## 2. Target users

| Persona | Needs |
| --- | --- |
| Owner | Create/manage workspace, control access, configure billing (future), view organization-wide metrics and audit trail. |
| Administrator | Manage members, pipelines, custom fields, imports/exports, notification settings and all lead data. |
| Manager | Assign and monitor leads, manage stages/tasks, view team performance and reports. |
| Employee | Create and update assigned leads, add notes, complete follow-up tasks, use configured fields and pipeline. |
| Prospect/customer | Interacts through captured contact data; not an authenticated platform user in initial scope. |

## 3. Scope

### 3.1 In scope — core platform

| ID | Requirement | Notes |
| --- | --- | --- |
| FR-01 | Multi-tenant organization/workspace management | Users may belong to multiple workspaces; active workspace is server-side session state. |
| FR-02 | Authentication and server-enforced authorization | Email/password with opaque session cookies; permission checks in services. |
| FR-03 | Memberships and roles | Owner, Administrator, Manager, Employee; invitations and role changes audited. |
| FR-04 | Lead CRUD | Create, read, update, soft-delete/restore; generic relational core fields. |
| FR-05 | Lead source, tags, assignment, search, filtering, pagination | Tenant-defined sources/tags; assignment only to active members. |
| FR-06 | Configurable pipelines and stages | Ordered stages, closed-state marker, persisted stage changes. |
| FR-07 | Lead activity timeline | Notes, assignment changes, stage changes, custom-field changes, import events; actor and UTC timestamp. |
| FR-08 | Follow-up tasks | Due dates/times, assignee, status, priority, reminders; today/upcoming/overdue/completed views. |
| FR-09 | Basic dashboard | Total/new leads, leads by stage/source, tasks due today, overdue tasks, recent activity. All tenant-scoped and computed from data. |
| FR-10 | Tenant-defined custom fields | Supported types and validation; controlled value storage; no arbitrary JSON lead blob. |
| FR-11 | CSV import/export | Template validation, row-level errors, permission checks, audit events, tenant-scoped files. |
| FR-12 | Audit events | Append-only events for sensitive/important actions. |
| FR-13 | Responsive UI | Desktop and mobile browsers with accessible labels, loading/empty/error/success states. |
| FR-14 | Reports | Lead counts by stage/source and follow-up status; export guarded by permissions. |
| FR-15 | Team settings | Member list, invitations, role changes, deactivation. |
| FR-16 | Notification preferences | In-app notifications initially; provider adapter for email/SMS later. |

### 3.2 Reference configuration — real estate brokers

Used to validate configurability, not to constrain the domain.

**Lead fields:** Customer name, phone number, budget, preferred location, property type, number of bedrooms.

| Reference field | Modeling decision |
| --- | --- |
| Customer name | Generic `leads.name` |
| Phone number | Generic `leads.phone_e164` (India `+91` default) |
| Budget | Generic `budget_min_amount`, `budget_max_amount`, `currency` |
| Preferred location | Generic `preferred_location` |
| Property type | Tenant custom field `property_type` (`SELECT`) |
| Number of bedrooms | Tenant custom field `bedrooms` (`NUMBER`) |

**Reference pipeline:** New enquiry → Requirement collection → Property matching → Site visit scheduled → Negotiation → Deal closed.

The pipeline is a configurable template applied to a new workspace. `Deal closed` is marked as a closed stage. Stage names, order, colors and closed state are tenant data, not enum constants in code.

### 3.3 Explicitly out of initial scope

- Property inventory, property matching and detailed site-visit management.
- Official WhatsApp Business integration, website lead capture widgets.
- Billing/plan enforcement (data model reserved; no charging logic).
- Microservices, Kafka, Kubernetes.
- Public API tokens/partner API.
- Attachments in the first core release; security design reserves a tenant-scoped table if enabled later.

These can be prioritized after discovery/pilot validation and a documented need.

## 4. Non-functional requirements

| ID | Requirement | Initial target |
| --- | --- | --- |
| NFR-01 | Tenant isolation | Every tenant-owned read/mutation scoped by authenticated server-side tenant; negative cross-tenant tests mandatory. |
| NFR-02 | Security | Password hashing (BCrypt), CSRF protection, secure cookies, input validation, audit logging, no secrets in repository. |
| NFR-03 | Performance | Lead list paged server-side (default 25, max 100); indexes on tenant + common filters; query review for dashboard aggregates. |
| NFR-04 | Availability/backup | Documented backup/restore before pilot; target PITR/daily snapshot pending infra confirmation. |
| NFR-05 | Data integrity | UUID IDs, FKs, composite tenant keys, soft-delete discipline, explicit transactions for multi-step operations. |
| NFR-06 | Time handling | UTC storage; IANA tenant/user timezone for due dates, reminders and display; DST-tested reminder logic. |
| NFR-07 | Accessibility | WCAG-oriented forms: labels, focus order, keyboard operation, error summaries, live regions for async state. |
| NFR-08 | API documentation | OpenAPI generated from annotated controllers; auth and error schemas documented. |
| NFR-09 | Testability | JUnit 5, Spring Boot Test, Testcontainers PostgreSQL, React Testing Library, Playwright critical flows. |
| NFR-10 | Maintainability | Small classes, module interfaces, DTO boundaries, ArchUnit boundary checks, no giant components/services. |
| NFR-11 | Observability | Structured logs with correlation IDs and tenant/user IDs; actuator health without sensitive details. |
| NFR-12 | India-first defaults | `Asia/Kolkata`, `en-IN`, INR, `+91` phone normalization; support other values without code changes. |

## 5. Permission model summary

Permissions are named `resource:action` and evaluated server-side.

| Capability | Owner | Admin | Manager | Employee |
| --- | --- | --- | --- | --- |
| View workspace settings / audit | Yes | Yes | Limited | No |
| Update workspace, pipelines, custom fields | Yes | Yes | No | No |
| Invite/manage members, change roles | Yes | Yes | No | No |
| Create leads | Yes | Yes | Yes | Yes |
| View leads | All | All | All | Assigned by default; visibility scope configurable later |
| Update assigned/all leads | All | All | All | Assigned only |
| Assign leads | Yes | Yes | Yes | No |
| Delete/restore leads | Yes | Yes | No | No |
| Configure tags/sources | Yes | Yes | Yes | No |
| Import CSV | Yes | Yes | No | No |
| Export CSV | Yes | Yes | Yes | No (configurable later) |
| Manage tasks | All | All | All | Assigned tasks only |
| View reports/dashboard | All | All | All | Scoped to visible leads |

Ownership transfer and workspace deletion are owner-only and require explicit confirmation plus audit events. Role definitions are configuration data; permission codes are stable identifiers in code.

## 6. Assumptions and open questions

### Assumptions applied unless changed before approval

1. **Workspace URL strategy:** single application host with a server-side workspace switcher. Subdomain-based tenancy is deferred.
2. **Session auth:** opaque rotating cookie sessions; no browser-stored JWT. Email verification and password reset are implemented before pilot, not necessarily in the first slice.
3. **Employee visibility:** assigned leads only by default; a tenant-configurable visibility scope is a later enhancement.
4. **Phone parsing:** India `+91` default and E.164 storage initially; a vetted phone library is added when international parsing is required.
5. **CSV limits:** 5 MB / 5,000 rows initially; configurable before pilot.
6. **Dashboard refresh:** query-on-load plus manual refresh; no real-time streaming initially.
7. **Deployment region:** India-hosted environment preferred; final provider/region to be confirmed. DPDP Act alignment to be reviewed before pilot.
8. **Custom field caps:** 80 active definitions per tenant, 500 options per select field initially; revisit after discovery.
9. **Attachments/notifications:** in-app notifications first; email/SMS adapters behind an interface, provider chosen later.

### Decisions needed before pilot, not before first slice

- Backup retention, RPO/RTO and allowed maintenance windows.
- Email/SMS provider and sender identity.
- Billing/pricing model and whether plan limits are enforced.
- Whether employees should see unassigned leads by default.
- Which verticals to validate after real-estate brokers.

## 7. Definition of done (per feature)

A feature is done only when it has a migration where needed, boundary validation, authorization and tenant scoping, UI loading/empty/success/error states, automated tests for behavior and important edge cases, passing build/tests, updated docs, no secrets/debug bypasses, and no mocked production behavior.
