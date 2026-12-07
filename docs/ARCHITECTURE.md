# Architecture (v0.1 — Phase 0)

## 1. Architectural style

A **modular monolith** with explicit module boundaries, one deployable backend, one PostgreSQL database and one React SPA. Modules are cohesive, communicate through public interfaces and in-process events, and keep JPA entities/repositories internal. Microservices, Kafka and Kubernetes are not introduced without a written problem statement, alternatives and approval.

## 2. Technology baseline

| Layer | Choice | Rationale |
| --- | --- | --- |
| Backend runtime | Java 17 LTS, Spring Boot 3.x | Local JDK 17 available; mature Spring Boot support. Java 21 upgrade can be evaluated via toolchain config. |
| Build | Maven wrapper | Reproducible builds without a globally installed Maven. Gradle CLI is absent; Maven is conventional for Spring Boot. |
| Persistence | PostgreSQL 16+, Spring Data JPA, Flyway | Relational integrity, UUID/composite FKs, JSONB where controlled, versioned migrations. |
| API docs | springdoc-openapi | Generated OpenAPI from annotated controllers; no separate spec drift. |
| Security | Spring Security, BCrypt, opaque session cookies, CSRF | Avoids browser-stored tokens; server can revoke sessions and owns active tenant. |
| Frontend | React + TypeScript + Vite | Required stack; typed clients and fast local development. |
| Routing/server state | React Router, TanStack Query | Nested route structure; cache invalidation and explicit loading/error states. |
| Forms | React Hook Form + Zod | Shared validation, accessible field errors, small re-renders. |
| UI components | MUI Core (MIT) + CSS design tokens | Accessible keyboard-friendly primitives and responsive layout without paid components. Advanced paid data grid is not used. |
| HTTP | Native `fetch` in typed client | Avoids an extra HTTP dependency; all API access centralised. |
| Tests | JUnit 5, Spring Boot Test, Testcontainers, RTL, Playwright, ArchUnit | Covers service, API, DB isolation, component and critical end-to-end flows. ArchUnit is test-only and enforces module rules. |
| CI/container | Docker, GitHub Actions once git exists | Local parity and automated verification. |

New dependencies require a short note in the PR/phase report: why needed, alternatives considered and license implications.

## 3. Backend package layout and module boundaries

```text
backend/src/main/java/com/universalleads/
├── UniversalLeadPlatformApplication.java
├── common/
│   ├── api/            # DTO base, paged response, error envelope
│   ├── error/          # exception types, @RestControllerAdvice
│   ├── security/       # current user/tenant context interfaces
│   ├── tenancy/        # TenantScopedEntity base, scope helpers
│   ├── time/           # Clock, timezone conversion
│   └── validation/     # reusable validators
├── config/             # Spring configuration (no business rules)
└── modules/
    ├── identity/       # User, credential, session, auth endpoints
    ├── tenancy/        # Tenant, membership, invitation, workspace endpoints
    ├── authorization/  # Permission catalogue, policy evaluator
    ├── leads/          # Lead core, source, tag, assignment, import/export
    ├── pipeline/       # Pipelines and stages
    ├── activities/     # Notes and lead timeline
    ├── tasks/          # Follow-ups and reminders
    ├── customfields/   # Definitions, options, controlled values
    ├── dashboards/     # Aggregates and configurable layouts
    ├── notifications/  # In-app inbox and provider ports
    ├── audit/          # Append-only audit events
    ├── integrations/   # Future WhatsApp/webhook adapters
    └── billing/        # Future plans/subscriptions
```

Each module follows:

```text
module/
├── api/           # public ports: service interfaces, query interfaces, DTOs, events
├── application/   # use-case services and orchestration
├── domain/        # entities and business rules
└── infrastructure/# repositories, mappers, adapters
```

### Dependency rules

- `common` depends on framework libraries only; no module depends are allowed in `common`.
- `identity` owns users/credentials/sessions. `tenancy` owns tenants/memberships/invitations and may reference the user ID from identity.
- `authorization` depends on identity + tenancy to resolve membership/role. Every protected module calls it through `AuthorizationPort`; roles are never checked by parsing UI state.
- `leads` may call `pipeline`, `customfields`, `activities`, `audit` and `authorization` APIs. It must not access another module's repository.
- `pipeline` must not depend on `leads`. Stage deletion is prevented through a published `StageUsageQueryPort` implemented by `leads`, or via FK with restrict semantics.
- `tasks` may reference a lead through `lead:id` but exposes its own task APIs. It calls `notifications` via a port, never writes notification tables directly.
- `dashboards` uses read-only query ports owned by `leads`/`tasks`/`pipeline`; it must not duplicate business rules.
- `audit` is append-only and provides `AuditPort` to all modules.
- `integrations` and `billing` are reserved; no implementation in core phases.

ArchUnit tests in Phase 1 enforce: no controller outside `api`, no repository outside `infrastructure`, no cross-module repository injection, and no persistence entity in controller signatures.

## 4. Request flow

```text
Browser
  -> TLS / same-origin / CSRF token
  -> Spring Security filter (session lookup, csrf, correlation id)
  -> TenantContext resolved from authenticated session (never request tenant_id)
  -> Controller: DTO validation only
  -> Application service: AuthorizationPort + domain rules + transaction
  -> Repository: tenant scoped by TenantContext / explicit tenant predicate
  -> PostgreSQL (FK/composite tenant constraints; RLS considered later)
  -> DTO response -> global error advice
```

For mutations affecting multiple tables (lead + activity + assignment history + audit), the application service owns an explicit `@Transactional` boundary. Cross-tenant references fail before writes.

## 5. Tenant context and authorization

- `CurrentContext` exposes `userId`, `activeTenantId`, `role/membershipId` and `correlationId` from `SecurityContext`, backed by the server-side session row.
- Request-supplied `tenantId` is rejected or ignored for access decisions. It may only be used in the explicit workspace-switch endpoint, which validates membership.
- `AuthorizationPort.hasPermission(permission)` and `requirePermission(permission)` are called in application services.
- Resource-level policies (e.g., employee may update only assigned leads) live in the owning module's policy class, not in controllers.
- All list queries include `tenant_id = :activeTenantId`; all updates/deletes include the same predicate. Repository base classes/test helpers reduce omission risk.
- Workspace switching re-resolves membership, clears server-side active tenant, rotates session id and requires frontend query-cache invalidation.

## 6. API design

### Conventions

- Base path: `/api/v1`.
- JSON only; UTF-8; ISO-8601 UTC timestamps with `Z`.
- Resource-oriented routes, plural nouns, kebab-case fields.
- Pagination: `?page=0&size=25&sort=createdAt,desc`; response `{ items, page, size, totalElements, totalPages }`.
- Filtering: explicit query params (`stageId`, `ownerUserId`, `sourceId`, `status`, `search`, `from`, `to`, `tagId[]`).
- Idempotent creation: clients may send `Idempotency-Key` on POST create/import endpoints; server stores key per tenant/user with result fingerprint.
- Error envelope:

```json
{
  "error": {
    "code": "LEAD_NOT_FOUND",
    "message": "Lead is not available in this workspace.",
    "fieldErrors": [],
    "correlationId": "01J..."
  }
}
```

HTTP status mapping: 400 validation, 401 unauthenticated, 403 unauthorized/tenant mismatch (avoid existence leakage), 404 not found in active tenant, 409 conflict/version mismatch, 422 business rule violation, 429 rate-limited, 500 generic (no stack trace).

### Initial endpoint map

| Area | Endpoints |
| --- | --- |
| Auth | `POST /auth/login`, `POST /auth/logout`, `GET /auth/session`, `GET /auth/csrf` |
| Workspaces | `GET/POST /workspaces`, `POST /workspaces/{id}/switch` |
| Members | `GET/POST /workspaces/{id}/members`, `PATCH/DELETE /members/{memberId}` |
| Leads | `GET/POST /leads`, `GET/PATCH/DELETE /leads/{id}`, `POST /leads/{id}/assign`, `PATCH /leads/{id}/stage`, `GET /leads/{id}/activity`, `POST /leads/{id}/notes` |
| Pipelines | `GET/POST /pipelines`, `GET/PATCH/DELETE /pipelines/{id}`, `GET/POST /pipelines/{id}/stages`, `PATCH /stages/{stageId}` |
| Tasks | `GET/POST /tasks`, `GET/PATCH/DELETE /tasks/{id}`, `GET /tasks/today`, `/upcoming`, `/overdue`, `/completed` |
| Custom fields | `GET/POST /custom-fields`, `PATCH/DELETE /custom-fields/{id}`, `GET/PATCH /custom-fields/{id}/options` |
| Dashboard/reports | `GET /dashboard/summary`, `GET /reports/leads-by-stage`, `GET /reports/leads-by-source` |
| Import/export | `POST /leads/import`, `GET /leads/export` |
| Audit | `GET /audit-events` with filters and pagination |

OpenAPI UI is available in local/dev profiles and disabled or protected in production. Schema names describe DTOs, never entities.

## 7. Asynchronous work and reliability

- Initial phases use synchronous request handling; no message broker.
- Reminder scanning and CSV imports run as idempotent background jobs with retry counters, leases and deterministic job keys.
- If asynchronous events are introduced, writes go to `outbox_events` in the same transaction as the aggregate change; a publisher relays them at-least-once with idempotent consumers.
- Job payloads carry tenant ID from the originating authenticated context and are revalidated against tenant membership before any notification or export is delivered.

## 8. Frontend structure and UI outline

```text
frontend/src/
├── app/              # router, providers, error boundary, query client
├── components/       # design-system primitives (Button, Field, DataTable, states)
├── features/
│   ├── auth/         # login, session bootstrap
│   ├── workspaces/   # switcher, settings shell
│   ├── leads/        # list, filters, detail, form, assignment, stage control
│   ├── pipelines/    # board and stage settings
│   ├── tasks/        # today/upcoming/overdue/completed
│   ├── dashboards/   # summary cards and charts
│   ├── reports/      # stage/source reports
│   ├── team/         # members and roles
│   ├── customfields/ # settings forms
│   └── audit/        # audit table
├── lib/api/          # typed client, generated/zod-validated DTO types, query keys
├── lib/i18n/         # en-IN formatting helpers
└── styles/            # tokens, responsive utilities
```

### Navigation and routes

Desktop: left sidebar + top workspace switcher/user menu. Mobile: collapsible drawer and compact header. Only implemented routes are shown; no dead/fake buttons.

| Nav item | Route | Phase |
| --- | --- | --- |
| Login | `/login` | 1 |
| Leads | `/leads`, `/leads/:id`, `/leads/new` | 1–2 (first slice uses minimal CRUD) |
| Dashboard | `/dashboard` | 4 |
| Pipelines | `/pipelines` | 3 |
| Follow-ups | `/tasks`, `/tasks/:view` | 3 |
| Reports | `/reports` | 4 |
| Team | `/team` | 1/5 |
| Settings | `/settings/*` | 3–5 |

### Cross-cutting UI rules

- Every form control has a visible label; errors are associated via `aria-describedby` and summarised at form top.
- Loading skeletons, explicit empty states, success toasts and retryable error states are required per screen.
- Query keys include workspace ID; workspace switch/logout clears the query cache.
- Permission gates hide/disable controls only as UX; every action revalidated by the server.
- Tables are keyboard accessible, sortable via header buttons, and paginated; mobile cards replace wide tables where needed.
- Dates/times/currency formatted from tenant timezone/locale (`en-IN`, INR) while API values remain UTC.

## 9. Testing strategy

| Level | Tool | Coverage |
| --- | --- | --- |
| Domain/service unit | JUnit 5 | Permission decisions, custom-field validation, stage transitions, reminder timezone logic. |
| Repository/integration | Spring Boot Test + Testcontainers PostgreSQL | Migrations, composite FKs, soft delete, query scoping, concurrency/version checks. |
| Web layer | MockMvc/`@WebMvcTest` | DTO validation, error envelope, status codes, OpenAPI-sensitive signatures. |
| Tenant isolation | Spring Boot Test + Testcontainers | Cross-tenant read/update/delete/export/job/notification negative tests for every resource. |
| Frontend component | React Testing Library | Forms, validation, loading/empty/error states, permission-based UX. |
| End-to-end | Playwright | Login → workspace → lead create/list/detail; later pipeline drag/assignment/tasks/import. |
| Boundaries | ArchUnit | Module dependency and DTO/entity rules. |

CI runs lint/type-check, unit tests, backend `verify`, frontend build and Playwright smoke tests once git/CI setup exists.

## 10. ADR-style decisions (initial)

| ID | Decision | Alternatives considered | Status |
| --- | --- | --- | --- |
| ADR-001 | Modular monolith with interfaces | Microservices, serverless functions | Accepted for initial delivery; revisit with scaling evidence. |
| ADR-002 | Flyway over Liquibase | Liquibase XML/YAML | Accepted: SQL-first, simple rollback/version story. |
| ADR-003 | Opaque cookie sessions | JWT in localStorage, JWT cookies | Accepted: revocation and server-owned active tenant; CSRF mitigated. |
| ADR-004 | Controlled custom-field tables | Single JSONB lead blob, EAV-only strings | Accepted: typed validation/indexing without hardcoding verticals. |
| ADR-005 | Application scoping mandatory; RLS later | RLS on day 1 | Accepted; RLS requires transaction-scoped `SET LOCAL` and pool reset proof. |
| ADR-006 | Maven wrapper | Globally installed Maven, Gradle wrapper | Accepted: local Maven/Gradle CLI absent; wrapper is reproducible. |
| ADR-007 | MUI Core MIT | Custom CSS-only components, paid grids | Accepted for accessible primitives; no paid dependency. |
