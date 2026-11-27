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
