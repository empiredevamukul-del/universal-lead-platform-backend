# Security and Tenant Isolation Plan (v0.1 — Phase 0)

Security, tenant isolation, data integrity and maintainability are release-critical. This is a plan, not evidence of implementation.

## 1. Trust boundaries

| Boundary | Rule |
| --- | --- |
| Browser → API | TLS (production), CSRF token on mutating cookie-auth requests, strict input validation. |
| API → application service | Controller passes DTOs + `CurrentContext`; no tenant ID as proof of access. |
| Service → database | Every tenant-owned query/mutation includes active tenant predicate and composite tenant FKs. |
| Service → background job/outbox | Job carries originating tenant/user context; consumer revalidates membership before side effects. |
| Service → external provider | Secrets from environment/secret manager only; tenant/user identifiers mapped to opaque provider references; no raw PII in logs. |
| Admin/maintenance | Break-glass access is audited, time-boxed and never used for normal product flows. |

## 2. Authentication

- Email + password registration/login for the first owner and invited users; BCrypt strength 12 (configured via env), constant-time account enumeration mitigation.
- Opaque session token: random 256-bit value; only SHA-256 hash stored in `sessions`. Cookie flags: `HttpOnly`, `Secure`, `SameSite=Lax` (Strict where compatible), host-only, scoped path.
- Session id rotation on login, workspace switch and privilege change; absolute + idle expiry; logout revokes server-side row.
- CSRF: synchronizer token delivered to authenticated SPA, required for `POST/PATCH/PUT/DELETE`; `Origin`/`Referer` checked.
- Email verification and password reset required before pilot: single-use, hashed, expiring tokens; reset invalidates other sessions.
- Rate limiting per IP + account: login, invite acceptance, password reset and import endpoints; 429 responses with `Retry-After`.
- No JWT in localStorage/sessionStorage, no credentials in URLs, no secrets in source.
- Audit login success/failure (without password), logout, session revocation, workspace switch, role change.

## 3. Authorization

- Permission catalogue uses stable `resource:action` codes. Roles map to permissions server-side; role strings never drive UI-only checks.
- `AuthorizationPort.requirePermission(...)` in application services; resource policies (assigned-only access) in owning modules.
- Every endpoint declares its required permission in OpenAPI description and is covered by positive + negative tests.
- Deny by default. A 403 response does not reveal whether an entity exists in another tenant.
- Bulk operations validate permission and tenant ownership for every selected ID before any write; mixed-tenant selections fail the whole request.
- Imports/exports require explicit permission; export query is tenant scoped and audited with row count and filter summary.
- Team role changes require owner/admin; owner count invariant and self-demotion safeguards enforced server-side.

### Permission matrix

See [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md#5-permission-model-summary). Key defaults: employees see assigned leads only; managers cannot delete leads or configure custom fields; export is owner/admin/manager; import is owner/admin; audit read is owner/admin.

## 4. Multi-tenant isolation rules

### Authoritative context

1. Security filter resolves session → user → active membership/tenant.
2. `TenantContext` is request-scoped and set only from this server-side chain.
3. Request-supplied `tenant_id` in body/query/header is ignored for access control. Unexpected `tenantId` fields in protected DTOs are rejected where strict DTOs are used.
4. Workspace switch verifies active membership for the target tenant before updating the session, rotating CSRF/session state and emitting an audit event.

### Query and mutation rules

- Every tenant-owned table carries `tenant_id NOT NULL` and composite FKs where relationships exist.
- Repository base methods require tenant ID; custom JPQL/native queries are reviewed in PRs and tested.
- Updates/deletes use `WHERE id = :id AND tenant_id = :tenantId`; zero affected rows maps to 404 in active tenant.
- Nested resources (`/leads/{id}/notes`, stage changes, task links, options, exports, attachments) verify parent tenant ownership before child access.
- Reports/dashboards aggregate only from active-tenant predicates; no global cache without tenant key.
- Background jobs derive tenant from an authenticated request or durable outbox event and recheck membership; job admin endpoints are owner/admin only.
- Notifications verify recipient membership in the event's tenant before insert or delivery.
- File exports/import staging are tenant-namespaced; signed URLs expire and include no cross-tenant identifiers.
- Frontend query cache keys include workspace ID and are cleared on switch/logout; this is UX protection, not a security control.

### RLS position

Application scoping and tests are mandatory. RLS may be added in Phase 5 only with proven transaction-scoped pool variables (`SET LOCAL`), reset behavior, job/admin handling and negative tests. It is never the sole enforcement mechanism.

## 5. Required negative tests

| Scenario | Expected result |
| --- | --- |
| Tenant A GET/PATCH/DELETE Tenant B lead by UUID | 404 or 403; no data, no modification. |
| Tenant A lists leads with `?tenantId=B` | Only Tenant A data; parameter ignored/rejected. |
| Tenant A creates note/task on Tenant B lead | Denied before child write; no activity/audit leak. |
| Tenant A assigns lead to Tenant B user | 422/403; composite membership FK prevents persistence. |
| Tenant A reads B's custom field definitions/options | Denied; no option labels leaked in validation errors. |
| Tenant A imports CSV tagged as B / exports B filters | Denied, audited, no file produced. |
| Tenant A downloads B attachment or export token | Denied; signed URL invalid for A session. |
| Tenant A triggers job/outbox event with B tenant ID | Consumer rejects; no notification to B users. |
| Tenant A requests dashboard/report for B | Aggregates from A only. |
| Cross-tenant bulk update with mixed IDs | Whole request fails atomically. |
| Tenant A user removed from A then uses old session | Session active tenant rejected; tenant switch/login required. |
| Role escalation by sending role in request body | Ignored/rejected; server membership role authoritative. |

These tests run against Testcontainers PostgreSQL and MockMvc, not only mocked repositories.

## 6. Input validation and data protection

- Bean Validation at controllers; domain services revalidate business rules. Zod schemas mirror critical forms on the frontend but are never trusted.
- Strict length/range/regex rules: phone E.164, email, budget min ≤ max, custom field type-specific validation, CSV header/template checks.
- Parameterized queries/JPA only for data access; no string-concatenated SQL.
- Output encoding by React by default; no `dangerouslySetInnerHTML` without sanitizer and documented need.
- CSP, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, HSTS in production reverse proxy.
- Passwords, tokens, CSRF values, raw secrets and full PII excluded from logs/audit diffs. Audit before/after JSON passes through a redaction allowlist.
- File uploads (when enabled): content-type allowlist, size cap, malware scanning hook, storage key namespaced by tenant, no direct object URLs.

## 7. Secrets and configuration

- Environment variables only; `.env.example` contains names and placeholders, never values.
- Required env: `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `SESSION_COOKIE_SECRET` (if signing auxiliary cookies), `CSRF_SECRET`, `APP_BASE_URL`, `MAIL_*` (when provider added), `TIME_ZONE_DEFAULT=Asia/Kolkata`.
- Secrets mounted by orchestrator/secret manager in deployed environments. No production credentials in Flyway seed data or Dockerfiles.
- Local dev uses Docker Compose with disposable credentials and an explicit `local` profile. Demo/reference data is opt-in (`SPRING_PROFILES_ACTIVE=local,demo`) and never shipped in production images.

## 8. Audit and monitoring

Audit events required for: login/logout/failure, workspace create/switch, invitation/role changes, lead create/update/delete/restore, assignment/stage changes, custom field config changes, pipeline changes, import/export, task assignment completion changes, notification preference changes, audit access itself.

Structured log fields: `correlationId`, `userId` (pseudonymous ID), `tenantId`, `action`, `outcome`, `durationMs`. No request bodies, passwords, tokens or raw phone/email values in logs.

Health checks: liveness and readiness with DB connectivity; readiness does not expose version secrets or tenant counts publicly. Metrics endpoint protected.

## 9. Operational security

- Docker images run as non-root, minimal base, no build tools in runtime image.
- Dependency scanning and `mvn verify`/`npm audit` in CI where network permits; critical findings block release.
- Backup/restore documented and tested before pilot; restores include tenant-scoped verification and immutable audit/outbox tables.
- Incident runbook: revoke sessions, rotate secrets, disable invitations/imports, preserve audit logs, notify affected tenants.
- DPDP Act review before pilot: consent/notice for lead data, retention/deletion workflow, data subject request process, processor agreements.

## 10. Release gate

No release is considered secure until all negative isolation tests pass, secret scanning is clean, CSRF/session flags verified in a browser, audit redaction reviewed, backup restore rehearsed, and no debug bypass or default credentials remain in any active profile.
