# Universal Lead Management Platform

India-first, multi-tenant, configurable lead management SaaS. One workspace captures, organizes, assigns, tracks, follows up and converts leads across business verticals through tenant configuration rather than vertical-specific hardcoding.

**Current status:** Phase 1A/1B (setup, identity, tenancy, roles), Phase 2A (tenant-scoped lead lifecycle) and the BRD All Leads module (2026-12-09) are implemented: All Leads page with search/five filters/tabs, sources & campaigns, bulk import wizard, Excel export, multi-source webhook capture with duplicate detection, and round-robin assignment rules. See [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md) §10 for the BRD implementation report and known limitations. The live frontend UI is maintained in the separate `universal-lead-platform-frontend` repository; the `frontend/` folder in this repository is a stale monorepo snapshot.

## Features (current)

- Email/password registration and login with opaque, rotating server-side session cookies.
- CSRF-protected mutating requests; no JWT stored in browser storage.
- Multi-tenant workspaces: create a workspace, switch between workspaces, invite members.
- Role-based access control with `resource:action` permissions enforced on the server.
- Tenant-scoped leads with configurable pipelines and stages.
- Lead assignment, search/filter, and activity history.
- Audit log for tenant-sensitive actions.
- Responsive React single-page app with route guards.

## Tech stack

| Layer | Technologies |
| --- | --- |
| Frontend | React 19, TypeScript, Vite 7, Material UI 7, TanStack Query 5, React Router 7, React Hook Form + Zod |
| Frontend testing | Vitest, Testing Library, Playwright |
| Backend | Java 17, Spring Boot 3.5, Spring Web, Security, Data JPA, Validation, Actuator |
| Data | PostgreSQL 16, Flyway migrations, Hibernate (`ddl-auto: validate`) |
| API docs | springdoc OpenAPI / Swagger UI |
| Infrastructure | Docker, Docker Compose, Nginx |

## Repository structure

```text
.
├── backend/              Spring Boot application, Maven wrapper, Flyway migrations
├── frontend/             React + TypeScript + Vite application
├── infra/                Docker Compose stack (PostgreSQL, backend, frontend)
├── docs/                 Product, architecture, database, security and plan documents
├── .env.example          Example environment variables
└── README.md
```

## Prerequisites

| Tool | Version | Notes |
| --- | --- | --- |
| Node.js | >= 20.19 (22 LTS recommended) | Required for the frontend |
| JDK | 17 | Required for the backend |
| Docker Desktop | Current | Used for PostgreSQL and the full-stack Compose setup |
| PostgreSQL | 16+ | Only if you prefer a local install over Docker |

Optional: Playwright browsers for end-to-end tests (`npx playwright install chromium`).

---

## Run locally (recommended for development)

The frontend dev server proxies `/api` and `/actuator` to `http://localhost:8080`, so run the backend and frontend side by side.

### 1. Start PostgreSQL

```powershell
docker compose -f infra/docker-compose.yml up -d db
```

This starts PostgreSQL on `localhost:5432` with database `ulp`, user `ulp` and password `dev-only-change-me`.

> If you already run PostgreSQL locally on port 5432, stop that service first or change the published port in `infra/docker-compose.yml`.

### 2. Start the backend

Windows PowerShell:

```powershell
cd backend
$env:DATABASE_PASSWORD = "dev-only-change-me"
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
cd backend
DATABASE_PASSWORD=dev-only-change-me ./mvnw spring-boot:run
```

The backend starts on `http://localhost:8080`:

- Health: `http://localhost:8080/actuator/health`
- Swagger UI: `http://localhost:8080/api/v1/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/api/v1/api-docs`

Flyway applies the schema migrations automatically on startup.

### 3. Start the frontend

```powershell
cd frontend
npm ci
npm run dev
```

Open **http://localhost:5173**. The app redirects unauthenticated users to `/login`, where you can register a new account and workspace.

> **Windows note:** if PowerShell blocks `npm` with an execution-policy error, use `npm.cmd` (for example `npm.cmd run dev`) or run `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` once.

---

## Full stack with Docker Compose

```powershell
docker compose -f infra/docker-compose.yml up --build
```

| Service | URL |
| --- | --- |
| Frontend (Nginx) | http://localhost:5173 |
| Backend API | http://localhost:8080 |
| PostgreSQL | localhost:5432 |

Stop the stack with `docker compose -f infra/docker-compose.yml down`. Add `-v` to also delete the database volume.

---

## Configuration

Copy `.env.example` to `.env` and adjust values for your environment. Never commit real credentials.

| Variable | Default | Purpose |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `local` | Spring profile (`local` for development, `prod` in Docker Compose) |
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/ulp` | JDBC connection URL |
| `DATABASE_USER` | `ulp` | Database user |
| `DATABASE_PASSWORD` | `change-me-in-env` | Database password |
| `SECURE_COOKIE` | `false` | Sets the `Secure` flag on the session cookie (enable behind HTTPS) |
| `APP_BASE_URL` | `http://localhost:5173` | Frontend base URL used for links/invitations |
| `TIME_ZONE_DEFAULT` | `Asia/Kolkata` | Default workspace time zone |
| `LOCALE_DEFAULT` | `en-IN` | Default workspace locale |
| `DEFAULT_PIPELINE_NAME` | `Sales` | Name of the pipeline created for new tenants |
| `DEFAULT_PIPELINE_STAGES` | `New,Qualified,Proposal,Negotiation,Converted,Lost` | Default pipeline stages |
| `DEFAULT_PIPELINE_CLOSED_STAGES` | `Converted,Lost` | Stages treated as closed |
| `SWAGGER_ENABLED` | `true` | Enable/disable Swagger UI |
| `SERVER_PORT` | `8080` | Backend HTTP port |

> Spring Boot does not load `.env` automatically. Export the variables in your shell, pass them to Docker Compose, or configure them in your IDE run configuration.

### Matching database credentials

The Compose database and the backend's `local` profile have different fallback passwords:

- Compose: `dev-only-change-me`
- Backend `application-local.yml`: `ulp-local-password`

Either set `DATABASE_PASSWORD` when starting the backend (as shown above), or create `infra/.env` with `DATABASE_PASSWORD=ulp-local-password` before starting Compose. Keeping them aligned avoids authentication failures on startup.

---

## Frontend scripts

Run from the `frontend/` directory:

| Command | Description |
| --- | --- |
| `npm run dev` | Start Vite dev server on port 5173 |
| `npm run build` | Type-check and build production assets into `dist/` |
| `npm run preview` | Preview the production build |
| `npm run lint` | Run ESLint |
| `npm run typecheck` | Run TypeScript without emitting files |
| `npm test` | Run Vitest unit tests once |
| `npm run test:watch` | Run Vitest in watch mode |
| `npm run test:e2e` | Run Playwright tests (requires browsers) |

Install Playwright browsers once:

```powershell
cd frontend
npx playwright install chromium
```

## Backend commands

Run from the `backend/` directory:

| Command | Description |
| --- | --- |
| `.\mvnw.cmd test` | Run backend tests (`./mvnw test` on macOS/Linux) |
| `.\mvnw.cmd spring-boot:run` | Run the application locally |
| `.\mvnw.cmd package` | Build the executable JAR into `target/` |

Set `JAVA_HOME` to a JDK 17 installation if the wrapper picks up a different JDK.

---

## Opening the project in IntelliJ IDEA

The repository is a multi-root project with two independent builds. IntelliJ should be opened on **`backend/`** for the Spring Boot project; the frontend is a separate npm project.

1. **Open the backend**
   - Open the `backend` directory (the Maven `pom.xml` lives there, not at the repository root).
   - Set **File → Project Structure → Project SDK** to JDK 17.
   - IntelliJ 2023.x cannot import the Maven **3.10.2** wrapper. Set **Settings → Build, Execution, Deployment → Build Tools → Maven → Maven home path** to a local Maven 3.9.x installation, then **Reload All Maven Projects**. Without this, IntelliJ reports errors such as `java: package org.springframework.boot does not exist`.
   - Alternatively, change `backend/.mvn/wrapper/maven-wrapper.properties` to `apache-maven-3.9.11-bin.zip` (the CLI wrapper works fine with 3.10.2).
   - Run `com.universalleads.BackendApplication` with `DATABASE_PASSWORD=dev-only-change-me` in the run configuration's environment variables.
2. **Frontend**
   - Enable the **JavaScript and TypeScript** and **Node.js** plugins.
   - Set **Settings → Languages & Frameworks → Node.js** to your Node 20.19+/22 installation.
   - Run `npm ci` and `npm run dev` from the built-in terminal, or add an npm run configuration for `dev`.
3. Make sure PostgreSQL is running before starting the backend.

See [backend/README.md](backend/README.md) for a more detailed IntelliJ setup and troubleshooting guide.

---

## API overview

All endpoints are versioned under `/api/v1`. Authentication uses the `ULP_SESSION` HttpOnly cookie, and mutating requests require the `X-XSRF-TOKEN` header obtained from `/api/v1/auth/csrf`.

Main resource groups:

- `/auth` — register, login, logout, current session, CSRF token
- `/workspaces` — create, list and switch workspaces
- `/members` and invitations — team management and roles
- `/pipelines` — tenant pipelines and stages
- `/leads` — lead CRUD, assignment, search/filter, activity history
- `/audit` — audit events

Explore the live schema in Swagger UI at `/api/v1/swagger-ui.html`.

---

## Database migrations

Flyway migrations live in `backend/src/main/resources/db/migration`:

- `V1__identity_tenancy.sql` — users, workspaces, memberships, roles, sessions, audit
- `V2__pipelines_leads.sql` — pipelines, stages, leads, activity history

Hibernate runs in `validate` mode, so entities and migrations must stay in sync.

---

## Documentation

- [Product requirements](docs/PRODUCT_REQUIREMENTS.md)
- [Architecture and UI outline](docs/ARCHITECTURE.md)
- [Database design and ERD](docs/DATABASE_DESIGN.md)
- [Security and tenant isolation plan](docs/SECURITY.md)
- [Phased implementation plan and status](docs/IMPLEMENTATION_PLAN.md)

## Scope notes

- Real estate is a **reference tenant configuration**, not the core domain. Common lead fields remain generic; vertical-specific attributes such as property type or bedrooms are tenant-defined custom fields.
- The backend is a modular monolith. Planned modules include `identity`, `tenancy`, `authorization`, `leads`, `pipeline`, `activities`, `tasks`, `customfields`, `dashboards`, `notifications`, `audit`, `integrations`, `billing` (future) and `common`.
- Deployment target is Docker Compose for local development. No Kubernetes, Kafka or microservices without a documented need.

## Security notes

- Only placeholder values live in `.env.example`; never commit real credentials or production seed data.
- The active tenant is derived from the authenticated server-side session, never from client-supplied headers or body fields.
- UI permission checks are UX only; authorization is enforced in backend services.
- Session cookies are HttpOnly, rotating and server-side; CSRF protection is enabled for cookie-authenticated mutations.
- Enable `SECURE_COOKIE=true` whenever the app is served over HTTPS.

## Troubleshooting

| Symptom | Fix |
| --- | --- |
| `npm` cannot be loaded because running scripts is disabled | Use `npm.cmd`, or run `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` |
| Backend fails with a database authentication error | Ensure `DATABASE_PASSWORD` matches the Compose database password (see [Matching database credentials](#matching-database-credentials)) |
| Port 5432 already in use | Stop the local PostgreSQL service or change the published port in `infra/docker-compose.yml` |
| `Cannot connect to the Docker daemon` | Start Docker Desktop and wait for the engine to be ready |
| Vite starts but API calls fail | Confirm the backend is running on port 8080; Vite proxies `/api` there |
| Playwright cannot find a browser | Run `npx playwright install chromium` |
| Backend uses Java 8 | Set `JAVA_HOME` or the IntelliJ project SDK to JDK 17 |
