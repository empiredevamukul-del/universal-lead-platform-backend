# Universal Lead Management Platform

India-first, multi-tenant, configurable lead management SaaS. One workspace captures, organizes, assigns, tracks, follows up and converts leads across business verticals through tenant configuration rather than vertical-specific hardcoding.

**Current status:** Phase 1A/1B (setup, identity, tenancy, roles) and Phase 2A (tenant-scoped lead lifecycle, configurable pipelines and activity history) implemented and verified locally. Database-backed and browser E2E runs remain pending Docker/Playwright browsers. See [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md) for actual results and limitations.

## Repository inspection — 2026-11-27

| Check | Result |
| --- | --- |
| Files in repository root | None. No `frontend/`, `backend/`, `docs/`, manifests, source or config files found. |
| Git metadata | No `.git` directory; repository is not initialized. CI workflow cannot be enabled yet. |
| Existing conventions/package versions | None to preserve. |
| Java on PATH | Java 8 (`1.8.0_101`) only. |
| Other JDK available locally | Temurin 17.0.11 under `C:\Users\Devashish\.gradle\jdks\eclipse_adoptium-17-amd64-windows\jdk-17.0.11+9` (not on PATH). |
| Node / npm / pnpm | Not found on PATH. |
| Maven / Gradle CLI | Not found on PATH. Wrapper scripts will be used once network/tooling is available. |
| Docker / PostgreSQL CLI | Not found on PATH. |
| Builds/tests run in Phase 0 | None; there is no project to build yet. Version probes only. |

## Documentation

- [Product requirements](docs/PRODUCT_REQUIREMENTS.md)
- [Architecture and UI outline](docs/ARCHITECTURE.md)
- [Database design and ERD](docs/DATABASE_DESIGN.md)
- [Security and tenant isolation plan](docs/SECURITY.md)
- [Phased implementation plan and status](docs/IMPLEMENTATION_PLAN.md)

## Local commands (Phases 1–2A)

Backend (JDK 17 required; Maven wrapper pins Maven):

```powershell
$env:JAVA_HOME = 'C:\Users\Devashish\.gradle\jdks\eclipse_adoptium-17-amd64-windows\jdk-17.0.11+9'
.\backend\mvnw.cmd -f .\backend\pom.xml -B -ntp test
```

Frontend (Node 20.19+ required):

```powershell
cd frontend
npm ci
npm run lint
npm run typecheck
npm test
npm run build
npm run test:e2e   # requires Playwright browsers: npx playwright install chromium
```

Infrastructure (Docker required; not installed in the development environment used here):

```powershell
docker compose -f infra/docker-compose.yml up --build
```

Copy `.env.example` to `.env` for local overrides. Never commit real credentials.

## Target repository structure

```text
/
├── README.md
├── docs/
│   ├── PRODUCT_REQUIREMENTS.md
│   ├── ARCHITECTURE.md
│   ├── DATABASE_DESIGN.md
│   ├── SECURITY.md
│   └── IMPLEMENTATION_PLAN.md
├── backend/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   ├── Dockerfile
│   └── src/
│       ├── main/
│       │   ├── java/com/universalleads/...
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── application-local.yml
│       │       └── db/migration/...
│       └── test/
│           ├── java/com/universalleads/...
│           └── resources/...
├── frontend/
│   ├── package.json
│   ├── vite.config.ts
│   ├── tsconfig.json
│   ├── Dockerfile
│   └── src/
│       ├── app/
│       ├── components/
│       ├── features/
│       ├── lib/
│       └── styles/
└── infra/
    ├── docker-compose.yml
    ├── .env.example
    └── ci/...
```

Planned backend module boundaries (modular monolith, not microservices):

`identity`, `tenancy`, `authorization`, `leads`, `pipeline`, `activities`, `tasks`, `customfields`, `dashboards`, `notifications`, `audit`, `integrations`, `billing` (future), plus `common` for cross-cutting primitives. See [ARCHITECTURE.md](docs/ARCHITECTURE.md) for dependency rules.

## Key baseline decisions and assumptions

These are planning assumptions, not completed work. They will be revisited at approval gates.

| Area | Baseline |
| --- | --- |
| Backend | Java 17 LTS, Spring Boot 3.x, Maven wrapper, Spring Web/Security/Data JPA/Validation/Actuator, Flyway, PostgreSQL driver. |
| Frontend | React + TypeScript, Vite, React Router, TanStack Query, React Hook Form + Zod, MUI Core (MIT) for accessible primitives. Native `fetch` in a typed API client. |
| API | Versioned REST under `/api/v1`, OpenAPI via springdoc, consistent error envelope, server-side pagination/filtering/sorting. |
| Authentication | Opaque, rotating session cookie (HttpOnly/Secure/SameSite) stored server-side; no JWT in browser storage. CSRF protection enabled for cookie-auth mutating requests. |
| Tenancy | Active tenant comes only from the authenticated server-side session. Tenant ID in request body/query/header is never proof of access. |
| Authorization | RBAC with `resource:action` permissions. UI permission gates are UX only; services enforce authorization. |
| Migrations | Flyway, versioned SQL migrations. |
| Time | UTC stored in `timestamptz`; tenant IANA timezone applied for reminders and display. India defaults: `Asia/Kolkata`, `en-IN`, INR. |
| Demo data | Separate `local`/`demo` profile only. No shared production credentials or seeded production tenants. |
| Deployment | Docker Compose for local development. CI added once git is initialized. No Kubernetes, Kafka or microservices without documented need. |

## Important note on the real-estate reference configuration

Real estate is a **reference tenant configuration**, not the core domain. Common lead fields remain generic (`name`, `phone`, `email`, budget range, currency, preferred location). `Property type` and `Number of bedrooms` are tenant-defined custom fields in the reference config. Property inventory, matching and detailed site-visit management are deferred optional modules.

## Approval gate

The planning assumptions were approved, and Phase 1A/1B plus Phase 2A (minimal tenant-scoped lead lifecycle) were implemented locally. The next gate is database-backed verification followed by Phase 2B in [IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md). Remote Jira/Bitbucket sync is intentionally deferred; all work remains local.

No secrets, shared credentials or production seed data are committed. Docker Compose, Dockerfiles and CI configuration are present but unverified locally because Docker is not installed.
