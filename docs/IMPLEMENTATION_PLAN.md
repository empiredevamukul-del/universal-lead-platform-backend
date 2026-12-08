# Implementation Plan and Status (v0.3 — Phase 2A implemented locally)

This is the working checklist and changelog. Each phase begins with the file/module list and acceptance criteria below; at the end of each phase the implementation report must state what was implemented, important files changed, migrations added, tests/builds run with **actual** results, known limitations and the recommended next phase.

## 1. Current status

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Repository inspection, requirements, architecture, ERD, security, UI outline, build plan | **Complete — documentation only** |
| 1A/1B | Project setup, auth, workspace creation, membership/roles | **Verified locally** (DB-backed and E2E runs pending Docker/browsers) |
| 2 | Lead CRUD, source/tags, assignment, search/filter, activity history | Not started |
| 3 | Pipelines/stages, stage history, tasks/follow-up reminders | Not started |
| 4 | Custom fields, dashboard, reports, CSV import/export | Not started |
| 5 | Security hardening, isolation tests, responsive QA, backup/restore, pilot readiness | Not started |
| 6 | Validated extensions (WhatsApp, website capture, property modules) | Not started |

Legend: Not started / In progress / Implemented / Verified / Blocked.

## 2. Environment prerequisites and risks

| Item | Current observation | Action before implementation |
| --- | --- | --- |
| Repository empty | No files, no git metadata at Phase 0 | Git initialized in Phase 1B; `.gitignore` and `.editorconfig` added. |
| Java 8 on PATH, JDK 17 cached outside PATH | Temurin 17.0.11 under Gradle JDK cache | Used explicitly via `JAVA_HOME` for all Maven commands; documented in README. |
| Node/npm absent | No toolchain on PATH | Portable Node 26.13.1 + npm 11.20.0 under the OpenCode temp tools directory; versions pinned in `package.json` and CI image Node 22. |
| Maven/Gradle CLI absent | Use wrapper scripts | Maven wrapper generated and used successfully for compile/test. |
| Docker/PostgreSQL CLI absent | No local DB container tooling | Testcontainers tests skip with `disabledWithoutDocker = true`; DB-backed checks still need Docker or managed PostgreSQL. |
| Network/registry availability | Verified reachable | Maven Central, npm registry, Atlassian API and Bitbucket returned HTTP 200. |
| Secret storage | Not configured | Only `.env.example` committed; all values are placeholders or dev-only defaults. |

Phase 0 ran no builds because no project existed. Phase 1A/1B build/test results are recorded in section 8.

## 3. Changelog

| Date | Change | Verification |
| --- | --- | --- |
| 2026-11-27 | Phase 0 documentation created: README, PRD, architecture/UI outline, database ERD/design, security plan, implementation plan. | Repository inspected; all six docs written. No application build/tests applicable. |
| 2026-11-28 | Backend skeleton, Flyway identity/tenancy migration, authorization, audit and identity modules with controllers and tests. | `mvnw test`: 23 tests, 0 failures, 0 errors, 3 skipped (Docker absent). |
| 2026-11-28 | Frontend React/TypeScript app: typed API client, login/register, workspace create/switch, team and audit screens, unit and Playwright specs. | Typecheck/lint clean; Vitest 20/20 passed; production build succeeded. |

## 4. Detailed phase checklist

### Phase 0 — Discovery and planning (complete)

**Files created:** `README.md`, `docs/PRODUCT_REQUIREMENTS.md`, `docs/ARCHITECTURE.md`, `docs/DATABASE_DESIGN.md`, `docs/SECURITY.md`, `docs/IMPLEMENTATION_PLAN.md`.

**Acceptance criteria — met:**

- Existing files/conventions inspected and recorded.
- Missing information and risks documented.
- Target structure/module boundaries defined.
- PRD, ERD, architecture, security plan and phased checklist produced.
- First vertical slice recommended below.
- No broad code changes made.

---

### Phase 1 — Setup, identity, tenancy, membership, roles

Split into reviewable sub-phases.

#### Phase 1A — Repository/toolchain skeleton

**Files/modules to create:**

- `backend/pom.xml`, `backend/mvnw`, `backend/mvnw.cmd`, `.mvn/wrapper/*`
- `backend/src/main/resources/application.yml`, `application-local.yml`
- `backend/src/main/java/com/universalleads/UniversalLeadPlatformApplication.java`
- `backend/src/test/java/.../ArchitectureTest.java` (ArchUnit)
- `frontend/package.json`, `tsconfig.json`, `vite.config.ts`, `index.html`, `src/app/*` minimal shell
- `infra/docker-compose.yml`, `infra/.env.example`, `backend/Dockerfile`, `frontend/Dockerfile`
- Root `.gitignore`, `.editorconfig`
- CI workflow under `infra/ci/` or `.github/workflows/` only after git initialization

**Acceptance criteria:**

- Backend starts with JDK 17 and returns actuator health `UP` with PostgreSQL available.
- Frontend type-checks, lints and builds.
- Docker Compose starts PostgreSQL with disposable local credentials; no real secrets committed.
- ArchUnit rules fail on cross-module repository access or entity leakage in controllers.
- CI workflow runs `mvn verify`, `npm run lint`, `npm run typecheck`, `npm test`, `npm run build` once git exists.
- README documents exact local commands and version pins.

#### Phase 1B — Identity/tenancy vertical foundation

**Files/modules to create/change:**

- Migration `V1__identity_tenancy.sql`
- `modules/identity/**` (User, Credential, Session, login/logout/session endpoints)
- `modules/tenancy/**` (Tenant, Membership, Invitation, workspace create/switch/member endpoints)
- `modules/authorization/**` (permission catalogue, role map, `AuthorizationPort`)
- `common/security/**` (`CurrentContext`, session filter, CSRF wiring)
- DTOs/mappers and global error handling
- `frontend/src/features/auth/**`, `features/workspaces/**`, `features/team/**` minimal
- Tests: unit, MockMvc, Testcontainers, RTL, Playwright login/switch

**Acceptance criteria:**

- Owner can register, log in, create a workspace, invite/confirm a member and switch workspaces.
- Active tenant is resolved server-side from the session; request `tenantId` cannot alter access.
- Roles are membership-scoped and authorization is enforced in services.
- Session rotation, logout, CSRF and basic rate limiting work.
- Negative tests: cross-tenant membership use, role escalation via payload, stale session after membership removal.
- API OpenAPI documented; no entity returned from controllers.
- Email verification/password reset implemented before pilot (may be Phase 1D if time-boxed and documented).

---

### Phase 2 — Leads

#### Phase 2A — Minimal lead lifecycle (part of recommended first slice)

**Files/modules to create/change:**

- Migration `V2__pipelines_leads.sql` (includes default pipeline template applied through config)
- `modules/pipeline/**` (pipeline/stage read model + stage validation port)
- `modules/leads/**` (Lead entity, repository, DTOs, service, controller, policy)
- `modules/activities/**` (stage/assignment activity writes, timeline read)
- `frontend/src/features/leads/**` (list, form, detail, stage/assignment controls)
- `frontend/src/components/**` (DataTable, FilterBar, states, FormField)
- Tests: service, repository, MockMvc, RTL list/form, Playwright create→list→detail

**Acceptance criteria:**

- Authenticated tenant can create, list, paginate, search, filter, view, update, assign, stage-change and soft-delete leads.
- Common fields are generic; reference property fields are not hardcoded in `leads`.
- Assignment accepts only active members of the active tenant.
- Stage changes persist and append timeline entries atomically.
- Search/filter/sort/page work server-side with tenant predicate.
- Negative tests cover read/update/delete/assignment/stage/note access across tenants.
- UI has loading, empty, success, validation and error states; only implemented nav items are shown.

#### Phase 2B — Sources, tags, notes and full activity timeline

**Files/modules:** extend `leads`, `activities`; add sources/tags management UI in settings.

**Acceptance criteria:** tenant-defined sources/tags, lead tagging, editable notes with history, complete timeline, permission/tenant tests, accessible note form.

---

### Phase 3 — Pipelines, stages, tasks and reminders

**Files/modules to create/change:**

- Extend `pipeline`, `tasks`, `notifications`, `audit`; migration changes if needed
- Pipeline board frontend; stage reorder/config screen
- Task list views (`today`, `upcoming`, `overdue`, `completed`), create/edit/complete UI
- Reminder scheduler with idempotent keys, retry/backoff, timezone/DST tests
- Notification inbox/preferences UI

**Acceptance criteria:**

- Configurable stage order/name/color/closed state persisted; stage history visible.
- Removing a stage in use is blocked with a clear validation message.
- Tasks support due date/time, assignee, status, priority and reminders computed in tenant timezone.
- Reminder jobs are retryable/idempotent; duplicate fire does not duplicate notifications.
- Cross-tenant task/lead linkage, notification delivery and job context negative tests pass.

---

### Phase 4 — Custom fields, dashboard, reports, CSV

**Files/modules to create/change:**

- Migrations `V3__custom_fields.sql`, `V5__audit_outbox.sql`, `V6__search_indexes.sql`
- `modules/customfields/**`, `modules/dashboards/**`, reporting query ports
- CSV import/export application service + staging table if needed
- Settings UI for custom fields, dashboard/report pages, import/export UI
- OpenAPI schemas for all new DTOs

**Acceptance criteria:**

- Tenant can define supported field types with validation and options; values validated on create/update/import.
- Real-estate reference config (`property_type`, `bedrooms`, six-stage pipeline) can be applied via configuration, not code changes.
- Dashboard metrics are computed from tenant data (no hardcoded values); empty state shown for new tenants.
- Reports show leads by stage/source and follow-up status with permission checks.
- CSV import reports row-level errors and imports valid rows transactionally; export is tenant scoped and audited.
- Negative tests cover custom-field options, import/export, report filters and dashboard aggregates across tenants.

---

### Phase 5 — Hardening and pilot readiness

**Files/modules to create/change:**

- Security tests across every resource/job/notification/export
- Responsive QA fixes and Playwright mobile viewport suite
- Backup/restore runbook under `docs/` (e.g., `docs/OPERATIONS.md`)
- RLS evaluation document/spike, only implemented if safety criteria in `SECURITY.md` are met
- Final email verification/password reset, session/CSRF hardening, audit redaction review
- Dependency/secret scanning and CI gates

**Acceptance criteria:**

- Full tenant-isolation matrix in `SECURITY.md` passes against Testcontainers PostgreSQL.
- No secrets, debug bypasses, shared demo credentials or mocked production behavior.
- Mobile/desktop accessibility and responsive checks pass.
- Backup restore rehearsed with tenant data verification.
- Pilot readiness report records residual risks and go/no-go recommendation.

---

### Phase 6 — Validated extensions

Prioritize only after customer validation and a written need:

1. Official WhatsApp Business integration (outbox-backed, template approval, audit, tenant-scoped credentials).
2. Website lead capture (public tenant-scoped form/API with abuse protection).
3. Property inventory/matching.
4. Detailed site-visit management.

Each extension gets its own phase plan, migration, module boundary, API docs, tests and rollout gate. No extension is implied by core implementation.

## 5. Recommended first vertical slice

### Slice S1 — Authenticated, tenant-scoped lead lifecycle

Execute as Phase 1A + 1B + 2A, stopping before sources/tags UI, full activity UI, pipeline board, tasks, custom fields, dashboard, import/export and extensions.

**Why this slice:**

- Proves the highest-risk assumptions together: session-based tenant context, server-enforced authorization, Flyway migration, composite tenant FKs, DTO boundaries, module interfaces, typed frontend client and cross-tenant negative tests.
- Delivers a usable flow: log in → workspace → create lead → see it in list → open detail → assign/stage/change → soft-delete.
- Avoids fake dashboard metrics and placeholder buttons; unimplemented nav items stay hidden.

**In scope:**

1. Maven/React skeleton, Docker Compose PostgreSQL, toolchain docs and CI scaffold if git exists.
2. `V1` identity/tenancy/membership/session migration; `V2` pipeline/stage/lead core migration.
3. Login/logout/current session; workspace create/switch; owner + admin/manager/employee roles with service-level permission checks.
4. Default configurable pipeline applied to new workspace (reference six-stage template).
5. Lead create/list/get/update/soft-delete with generic core fields; pagination, basic search and stage/owner filters.
6. Assignment and stage change with atomic timeline entries.
7. Typed API client; Login, Leads list, Lead detail/form screens; loading/empty/error/success states.
8. Tests: ArchUnit, service unit, MockMvc, Testcontainers repository/isolation, RTL, one Playwright smoke flow.

**Out of scope for S1:** invitations email delivery provider, password reset UI, tags/sources management UI, custom fields UI, pipeline board drag/drop, tasks/reminders, dashboard/reports, CSV, RLS, attachments, extensions.

**S1 done criteria:**

- All S1 endpoints and screens work end to end with real APIs and real database.
- Cross-tenant negative tests pass for list, get, update, delete, assign and stage change.
- `mvn verify`, frontend lint/typecheck/test/build and Playwright smoke pass with actual results recorded.
- Docs updated with any assumption changes; no secrets or production seed data.

## 6. Per-phase report template

At the end of each approved phase, report exactly:

1. **Implemented** — concise feature list.
2. **Important files changed** — paths grouped by backend/frontend/docs/infra.
3. **Database migrations added** — filename + purpose.
4. **Tests/builds run and actual results** — command, pass/fail, counts/errors if available.
5. **Known limitations** — honest list, including anything intentionally deferred.
6. **Recommended next phase** — and any decision needed.

## 7. Approval gate

The Phase 0 plan and baseline assumptions were approved before code changes. Phase 1A/1B and Phase 2A are complete locally with the limitations recorded in §9. The next gate is database-backed verification followed by Phase 2B; remote Jira/Bitbucket sync remains intentionally deferred. No secrets, shared credentials or production seed data have been created.

## 8. Phase 1A/1B implementation report (2026-11-28)

### 8.1 Implemented

- **Backend:** Spring Boot 3.5.16 / Java 17 modular monolith skeleton, Maven wrapper, Flyway, springdoc OpenAPI, Actuator health, consistent error envelope with correlation IDs, ArchUnit module rules.
- **Identity/tenancy:** registration, login/logout/current session/CSRF bootstrap, opaque rotating `ULP_SESSION` cookie backed by server-side session rows, workspace create/list/switch, membership invite/role change/deactivation/invitation acceptance, role-scoped permission catalog, append-only audit events. Active tenant is resolved only from the server-side session; request parameters cannot select a tenant.
- **Frontend:** React 19.3.1 + TypeScript 5.9.3 + Vite 7.3.8, typed `fetch` client with CSRF header, React Query session/auth state, React Hook Form + Zod validation, MUI 7 components, login/register/workspace/team/audit/invitation-accept screens, route guards, loading/empty/error states, RTL tests and a Playwright smoke spec.
- **Setup/config:** `.gitignore`, `.editorconfig`, `.env.example`, backend/frontend Dockerfiles, `infra/docker-compose.yml`, `frontend/nginx.conf`, `bitbucket-pipelines.yml`.

### 8.2 Important files changed

- **Backend:** `backend/pom.xml`, `backend/src/main/resources/application.yml`, `application-local.yml`, `db/migration/V1__identity_tenancy.sql`, `common/**`, `modules/identity/**`, `modules/authorization/**`, `modules/audit/**`, and tests under `backend/src/test/java/com/universalleads/**`.
- **Frontend:** `frontend/package.json`, `vite.config.ts`, `tsconfig.json`, `eslint.config.js`, `playwright.config.ts`, `index.html`, `src/app/**`, `src/components/**`, `src/features/**`, `src/lib/**`, `src/test/**`, `e2e/lead-platform.spec.ts`.
- **Docs/config:** `README.md`, `docs/IMPLEMENTATION_PLAN.md`, `.gitignore`, `.editorconfig`, `.env.example`, `infra/docker-compose.yml`, `bitbucket-pipelines.yml`.

### 8.3 Database migrations added

- `V1__identity_tenancy.sql` — creates `tenants`, `users`, `memberships`, `sessions`, `invitations`, `audit_events` with tenant-scoped foreign keys, membership uniqueness, session token hashes and audit correlation IDs. No seed data or production credentials.

### 8.4 Tests/builds run and actual results

| Command | Result |
| --- | --- |
| `.\backend\mvnw.cmd -DskipTests compile` (JAVA_HOME=Temurin 17) | `BUILD SUCCESS`; 67 main sources compiled. |
| `.\backend\mvnw.cmd test` | `BUILD SUCCESS`; **23 tests run, 0 failures, 0 errors, 3 skipped**. Skipped tests are `TenantIsolationIntegrationTest` because Docker is not installed (`disabledWithoutDocker = true`). |
| `npm run typecheck` | Passed with no TypeScript errors. |
| `npm run lint` | Passed with no warnings or errors. |
| `npm test` (`vitest run`) | **7 files, 20 tests passed**. |
| `npm run build` | Succeeded: 724 modules, `dist/index.html` + hashed assets; non-fatal warning that the 697 kB JS chunk exceeds Vite's 500 kB guidance. |
| `npm run test:e2e` | Spec written but **not executed** locally: Playwright browsers are not installed and no live backend/PostgreSQL was available. |
| `docker compose -f infra/docker-compose.yml up --build` | **Not executed**: Docker is not installed. |

### 8.5 Known limitations

- No database-backed test has actually run; Flyway SQL and JPA mappings are unverified against PostgreSQL. Testcontainers tests will execute automatically when Docker is available.
- No live HTTP end-to-end run. Session rotation, CSRF enforcement and cross-tenant denial are covered by unit/MockMvc tests only.
- Invitation email delivery is not implemented. The one-time raw token is returned to the authenticated inviter and must be shared securely; the invitee must already have an account.
- Rate limiting, email verification, password reset and ownership transfer are not implemented.
- `SECURE_COOKIE` defaults to `false` for local HTTP; production must enable it behind HTTPS.
- PostgreSQL row-level security remains deferred until pool/transaction behavior is proven.
- CI, Dockerfiles and Compose are written but unverified; the frontend bundle-size warning is accepted for this phase.
- Jira and Bitbucket sync/push is blocked: both Atlassian URLs require interactive sign-in and no scoped credentials, workspace/repository identifiers or remote URL were provided.

### 8.6 Recommended next phase

Proceed with **Phase 2A — minimal tenant-scoped lead lifecycle** (`V2` migration, generic lead fields, configurable pipeline/stages, create/list/detail/update/assign/soft-delete, server-side search/filter/pagination, atomic activity history, frontend lead screens and real cross-tenant negative tests). Decision needed before pilot: provide Docker or a managed PostgreSQL instance so the skipped Testcontainers and live E2E checks can run, and provide Bitbucket/Jira access for remote sync.

## 9. Phase 2A implementation report (2026-11-28)

### 9.1 Implemented

- **Backend:** tenant-scoped pipelines and stages, generic lead create/list/get/update/soft-delete, assignment to active workspace members only, stage changes within the lead's own pipeline, server-side search/pagination/stage/owner/unassigned filters, and atomic lead activity plus audit writes.
- **Tenant and role policy:** all lead reads and mutations derive the tenant from the server-side session, verify the owning tenant on every resource, and enforce `LEAD_READ`, `LEAD_CREATE`, `LEAD_UPDATE`, `LEAD_ASSIGN`, `LEAD_DELETE` and `PIPELINE_CONFIGURE`. Employees can create and see/change only leads assigned to them; managers can assign; owners/admins can delete.
- **Configuration:** new workspaces receive a default pipeline and stages from `app.defaults.pipeline-*` properties (reference six-stage Sales template), provisioned in the workspace-creation transaction. No property-specific or real-estate-specific field is hardcoded in the lead module.
- **Frontend:** protected `/leads` list and `/leads/:leadId` detail routes, a Leads navigation item, API-backed table with search/stage/owner/unassigned filters and pagination, RHF+Zod create dialog, detail timeline, stage/assignment controls, confirmed soft-delete, and loading/empty/error/success states. UI role gates mirror the documented employee/manager/admin rules.
- **API surface:** `GET/POST /api/v1/pipelines`, `POST /api/v1/pipelines/{id}/stages`, `PATCH /api/v1/pipelines/{id}/stages/{stageId}`, `GET/POST /api/v1/leads`, `GET/PATCH/DELETE /api/v1/leads/{id}`, `GET /api/v1/leads/{id}/activities`, `PATCH /api/v1/leads/{id}/stage`, and `PATCH /api/v1/leads/{id}/assign`.

### 9.2 Important files changed

- **Backend:** `backend/src/main/java/com/universalleads/modules/leads/**` (`api`, `application`, `domain`, `infrastructure`), `modules/identity/api/WorkspaceCreatedEvent.java`, `modules/identity/application/WorkspaceApplicationService.java`, `modules/authorization/api/MembershipLookup.java`, `modules/identity/application/MembershipLookupAdapter.java`, `backend/src/main/resources/application.yml`, and tests under `backend/src/test/java/com/universalleads/modules/leads/**` plus the extended `TenantIsolationIntegrationTest`.
- **Frontend:** `frontend/src/features/leads/**`, `src/lib/api/leads.ts`, `src/lib/api/pipelines.ts`, `src/lib/api/types.ts`, `src/lib/queryKeys.ts`, `src/lib/validation.ts`, `src/lib/permissions.ts`, `src/app/App.tsx`, `src/components/AppShell.tsx`, and related tests/test setup.
- **Docs/config:** `README.md`, `docs/IMPLEMENTATION_PLAN.md`, and `.env.example` (default pipeline configuration keys).

### 9.3 Database migrations added

- `backend/src/main/resources/db/migration/V2__pipelines_leads.sql` — creates `pipelines`, `pipeline_stages`, `leads` and `lead_activities` with composite tenant foreign keys, uniqueness constraints, tenant-scoped indexes, soft-delete consistency checks, and no seed or production data.

### 9.4 Tests/builds run and actual results

| Command | Result |
| --- | --- |
| `.\backend\mvnw.cmd -B -ntp test` (JAVA_HOME=Temurin 17) | `BUILD SUCCESS`; **40 tests run, 0 failures, 0 errors, 4 skipped**. The skipped tests are `TenantIsolationIntegrationTest` because Docker is unavailable (`disabledWithoutDocker = true`). |
| `npm run typecheck` | Passed with no TypeScript errors. |
| `npm run lint` | Passed with no warnings or errors. |
| `npm test` (`vitest run`) | **9 files, 34 tests passed**. |
| `npm run build` | Succeeded: 741 modules, `dist/index.html` + hashed assets (722.18 kB JS, 224.07 kB gzip). Non-fatal Zod comment warnings and the existing >500 kB chunk-size warning remain. |
| `npm run test:e2e` | Spec written but **not executed**: Playwright browsers are not installed and no live backend/PostgreSQL was available. |
| `docker compose -f infra/docker-compose.yml up --build` | **Not executed**: Docker is not installed. |

### 9.5 Known limitations

- Database-backed tests remain skipped; the `V2` SQL and JPA mappings have not been executed against PostgreSQL. No live HTTP end-to-end or browser smoke run has completed.
- Server-side sorting is not exposed; list results use a fixed `createdAt DESC` order. Search, stage, owner, unassigned filtering and pagination are server-side.
- Lead detail text editing is available through `PATCH /leads/{id}` but has no UI yet. Notes, sources, tags, the full editable activity timeline and the pipeline board are deferred to Phase 2B/3.
- Activity persistence/timeline reads live in the `leads` module rather than a separate `modules/activities/**` package; the module split can be revisited if a second activity producer justifies it.
- Default pipeline provisioning applies to workspaces created after this implementation; there is no backfill for workspaces created before `V2`.
- Existing Phase 1 limitations still apply: no invitation email delivery, password reset, rate limiting, ownership transfer, RLS, or verified Docker/CI run. Remote Jira/Bitbucket sync is intentionally deferred and all work remains local.

### 9.6 Recommended next phase

First unblock database-backed verification by providing Docker or a managed PostgreSQL instance, then run the skipped Testcontainers isolation tests and the Playwright smoke flow. After those checks pass, proceed with **Phase 2B — sources, tags, notes and full activity timeline**. No remote sync or push is recommended until the user reverses the current keep-it-local decision.

## 10. BRD All Leads implementation report (2026-12-09)

Implemented against `BRD_Lead_Management_All_Leads (2).docx` (v1.0, 08 Dec 2026) in the split repositories: backend at `Repos/universal-lead-platform-backend/backend`, frontend at `Repos/universal-lead-platform-frontend`. The earlier monorepo CSRF fixes were first synced into both clones (they were at the pre-fix snapshot).

### 10.1 Implemented

- **All Leads page (BRD §2–§3):** "Lead Management / Track and manage leads from all sources" header, Download All / Bulk Import / + Add lead (role-gated), 400 ms debounced server search incl. phone-format-insensitive matching (FR-24), five AND-combined multi-select filters (dates with IST presets + custom range, sources, statuses, assignees with in-list search + Unassigned, campaigns scoped by selected source), quick tabs All/Unassigned/Untouched/Converted/Lost with counts refreshing every 60 s, URL-persisted state, sticky table (Lead/Client/Source/Assigned To + follow-up/Created At in IST/Status/Actions), server sorting and pagination with "Showing x–y of N leads", per-row status pill (Lost requires a reason, Converted read-only), three-dot menu (open side panel, open full page, edit, assign, schedule follow-up, Call via `tel:` + logged, WhatsApp `wa.me`, soft-delete), bulk-actions bar (assign incl. round-robin pool, status, follow-up, export selected, delete), and an enhanced lead detail page (Call/WhatsApp/Email/More header, assignment & follow-up summary, Up next, contact, source/campaign/external ref, form answers, stage buttons, note form, activity timeline). Board view and column settings were **cancelled in the BRD itself (§3.8 annotation)** and are not built.
- **Lead form (§3.3–§3.4):** BRD Add/Edit dialog (source gear for Admins, priority, Assign-To incl. Auto round-robin, future follow-up validation, Site), phone normalisation to international format (FR-14), duplicate warning with open-existing/continue (FR-19), and required phone-or-email validation (FR-12).
- **Bulk import (§3.3, FR-10–FR-17):** four-step wizard (upload xlsx/xls/csv ≤5 MB/10,000 rows, review with per-row errors + error-report download + per-duplicate Skip/Update/Import-anyway, assign owners by round-robin pool/single/file column/unassigned, commit summary), template download (Leads + Instructions sheets, Appendix A), import-batch tagging and `Created by Bulk Import` activity.
- **Export (§3.2, FR-04–FR-09):** filtered Excel export with the BRD columns and IST filename; enforced `EXPORT_LEADS` permission plus audit rows (user/time/filters/row count); over 10,000 rows runs as a background export job with polling download.
- **Capture pipeline (§4):** webhook receivers for Meta, WhatsApp, Google, LinkedIn, Website and IndiaMART (`POST /api/v1/webhooks/{provider}` + Meta verification GET), per-provider secret generated from the Integrations screen (only the SHA-256 hash is stored), raw-payload storage, normalisation, phone/email validation with failed-event storage, duplicate detection by phone/email (activity on the existing lead, original assignee kept), source/campaign auto-resolution, external-ID idempotency, and round-robin assignment. `GET/POST /api/v1/integrations` backs the Integrations screen (webhook URL, connected status, last received).
- **Round robin (§5, FR-46–FR-58):** priority-ordered rules with source/campaign conditions and a default rule, weighted pools, atomic pointer move via `SELECT … FOR UPDATE` storing the last assignee ID, eligibility (active member, not on leave, optional checked-in/working-hours Mon–Sat 09:00–19:00 IST/maximum untouched), fallback manager or leave-unassigned, drag-reorder, create/edit dialog, dry-run Test button, employees' on-leave/checked-in flags (Team page + top-bar Check in), and a 5-minute retry job for unassigned leads (FR-52).
- **Masters (§1.3/§6):** Lead Sources page (seeded defaults on workspace creation + migration backfill), Lead Statuses page managing the default pipeline's stages with OPEN/CONVERTED/LOST types, campaigns auto-created from capture/import and listed for filters. New workspaces now receive the BRD 8-stage default pipeline (New, Contacted, 1st Call Done, Prospect, Proposal Sent, RNR, Converted, Lost); existing pipelines keep their stages with types backfilled by name.
- **Permissions (§8)** are enforced server-side: Sales Executives see only their own leads and cannot export/import/delete/assign; Managers can import/export/assign; only Admins/Owners manage sources, statuses, rules and integrations and delete leads.

### 10.2 Important files changed

- **Backend:** `db/migration/V3__all_leads_brd.sql`, `modules/leads/**` (new source/campaign/rule/import/export/integration/webhook services and controllers, extended lead lifecycle), `modules/authorization/**` (member availability lookup, Manager import permission), `modules/identity/**` (on-leave/checked-in membership flags + self-availability endpoint), `SecurityConfig` (public webhook routes), `application.yml` (BRD default stages, 5 MB multipart), `pom.xml` (Apache POI).
- **Frontend:** `features/leads/LeadsPage.tsx` (All Leads rewrite), `LeadFormDialog.tsx`, `BulkImportDialog.tsx`, `LeadDetailPage.tsx`, `features/settings/{LeadSourcesPage,LeadStatusesPage,AssignmentRulesPage,IntegrationsPage}.tsx`, `components/AppShell.tsx` (BRD menu + Check in), `lib/api/{leads,lookups,client,types}.ts`, `lib/{validation,permissions,queryKeys,formatDate}.ts`, `features/team/TeamPage.tsx` (availability switches), routes in `app/App.tsx`.

### 10.3 Database migrations added

- `V3__all_leads_brd.sql` — membership availability flags, `stage_type`, `lead_sources`, `campaigns`, `assignment_rules` (+ members), `import_batches`, `export_jobs`, `lead_integrations`, `webhook_events`, extended `leads` columns (company/source/campaign/external ref/form answers/priority/assignment/follow-up/last-activity/converted/lost reason/batch/site), activity `message`, indexes and the untouched backfill. Verified live against PostgreSQL 16.16 (Flyway applied cleanly after fixing an initial `ADD CONSTRAINT` syntax error; the failed attempt rolled back with no partial state).

### 10.4 Tests/builds run and actual results

| Command | Result |
| --- | --- |
| Backend `mvnw test` (JDK 17) | **BUILD SUCCESS — 49 tests run, 0 failures, 0 errors, 4 skipped** (Docker-gated isolation tests). New: phone normaliser, round-robin rotation/leave/fallback, provisioner seeding. |
| Frontend `npm run typecheck` / `npm run lint` | Clean. |
| Frontend `npm test` (`vitest run --pool=forks --maxWorkers=1`) | **9 files, 36 tests passed** (serial workers used; this machine is slow under parallel workers — `testTimeout` raised to 20 s and async-util timeout to 10 s). |
| Frontend `npm run build` | Succeeded: 824 modules, JS 847.74 kB (258.26 kB gzip); pre-existing >500 kB chunk warning remains. |
| Live API smoke (PostgreSQL 16.16 + backend on 8080 + Vite on 5173) | Login/workspace switch, seeded sources, rule create + dry-run test, 4-lead round-robin split (owner/viewer alternating) with `LEAD_AUTO_ASSIGNED` activity, duplicate 409 + force-create, follow-up + note, Lost-reason requirement, bulk assign, Excel export, template sheets, CSV import review/commit counts (1 imported / 1 skipped duplicate / 1 failed), WhatsApp webhook create + idempotent retry + wrong-secret 403, and employee 403s for other-assignee filter/export/delete all passed. A follow-up recheck **passed** after fixes for three defects found by this smoke: PostgreSQL unknown-type parameters for null date/batch params (sentinel values + boolean guards), counts result unwrapping (`List<Object[]>`), and phone-search clause grouping (FR-24). |
| New-workspace check | Fresh workspace provisions the BRD 8 stages with correct OPEN/CONVERTED/LOST types and 11 default sources. |
| Playwright E2E / Docker Compose | Still not executed: Playwright browsers and Docker are not installed. |

### 10.5 Known limitations

- Meta Lead Ads webhooks carry IDs only; fetching lead data via the Graph API (page access token) is not built — the receiver accepts enriched flat payloads. IndiaMART API polling (10-minute) is not built; use webhook forwarding.
- No in-app notification bell/push: assignees are notified via activity/audit records only (FR-43/FR-52 notification steps are partially met).
- Managers see all workspace leads (there is no team hierarchy in the data model yet, so §8 "Team" scoping equals workspace scope); Q8 remains open.
- Check-in is a manual top-bar toggle, not an attendance system; working-hours eligibility uses a fixed Mon–Sat 09:00–19:00 IST window.
- Export/import >10,000 rows: export runs as a background job (built); import is capped at 10,000 rows per file per FR-16.
- Duplicate-lookback setting (FR-44/Q3) is fixed to all-time; unknown import Lead Source values must be created under Lead Sources and re-uploaded (no in-wizard mapping UI).
- Existing Phase 1 limitations still apply (no email delivery/password reset/rate limiting/RLS; Docker/CI unverified). The backend repository still contains the stale monorepo `frontend/` snapshot — the live UI is the separate frontend repository. All work remains local; nothing was pushed.
