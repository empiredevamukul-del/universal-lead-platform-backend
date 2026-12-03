# Backend - Local Development

Spring Boot backend for the Universal Lead Management Platform.

- Java: **17**
- Spring Boot: **3.5.16**
- Maven wrapper: **3.10.2** (see the IntelliJ note below)
- Database: **PostgreSQL 16** via Docker Compose
- Default HTTP port: **8080**
- Default active profile: **local**

---

## 1. Prerequisites

### Required

1. **JDK 17** on `PATH`:

   ```powershell
   java -version
   ```

   Should show Java 17.x.

2. **Docker Desktop**, running. The backend requires PostgreSQL on `localhost:5432`.

3. **Maven**:
   - Command line: use the wrapper `.\mvnw.cmd`, or your installed Maven.
   - IntelliJ 2023.3: use installed **Maven 3.9.11**, not the 3.10.2 wrapper. See [section 4](#4-run-from-intellij-idea).

> On this development machine the Windows `postgresql-x64-19` service is not usable
> because the server binaries `postgres.exe` / `pg_ctl.exe` are missing. Use the Docker
> Compose database instead.

---

## 2. Create local environment files

Both files are git-ignored and must be created locally. Use the same database values in both
so IntelliJ, the CLI, and Docker Compose all agree.

### `backend/.env`

Used by the existing IntelliJ `BackendApplication` run configuration:

```powershell
@"
SPRING_PROFILES_ACTIVE=local
DATABASE_URL=jdbc:postgresql://localhost:5432/ulp
DATABASE_USER=ulp
DATABASE_PASSWORD=ulp-local-password
SERVER_PORT=8080
APP_BASE_URL=http://localhost:5173
SECURE_COOKIE=false
SWAGGER_ENABLED=true
"@ | Set-Content -Path .\backend\.env
```

### `infra/.env`

Docker Compose reads `.env` from the `infra/` directory. This overrides the Compose defaults
so the container is created with credentials that match `application-local.yml`:

```powershell
@"
DATABASE_NAME=ulp
DATABASE_USER=ulp
DATABASE_PASSWORD=ulp-local-password
"@ | Set-Content -Path .\infra\.env
```

> The root `.env.example` uses `change-me-in-env`; for this local setup use
> `ulp-local-password` instead. Never commit real credentials.

These values match `application-local.yml`, which already defaults to:

```yaml
username: ${DATABASE_USER:ulp}
password: ${DATABASE_PASSWORD:ulp-local-password}
```

So the CLI works even if no `.env` file is loaded.

---

## 3. Start PostgreSQL

Run this from the **repository root**, not from `backend/`:

```powershell
docker compose -f infra/docker-compose.yml up -d db
```

Wait until the container is healthy:

```powershell
docker compose -f infra/docker-compose.yml ps
```

Expected status: `Up ... (healthy)`.

| Setting | Value |
| --- | --- |
| Host | `localhost` |
| Port | `5432` |
| Database | `ulp` |
| User | `ulp` |
| Password | `ulp-local-password` |

These are disposable local development credentials. Do not use them in deployed environments.

---

## 4. Run from IntelliJ IDEA

1. Open this directory as the **IntelliJ project**:

   ```text
   E:\Empire\universal-lead-platform\backend
   ```

   Do **not** open the repository root; the Maven `pom.xml` lives in `backend/`.

2. Set **Project SDK** to JDK 17:

   ```text
   File -> Project Structure -> Project -> SDK -> 17
   ```

3. Set IntelliJ to use the installed Maven 3.9.11:

   ```text
   File -> Settings -> Build, Execution, Deployment -> Build Tools -> Maven
   Maven home path: C:\Program Files\Apache Software Foundation\apache-maven-3.9.11
   ```

   This is necessary because IntelliJ 2023.3 cannot import the project with the current
   Maven 3.10.2 wrapper. The failure appears in the IntelliJ log as:

   ```text
   Error in maven config parsing
   MavenProcessCanceledException: Unable to create injector ...
   ArtifactHandlerManager ... DefaultArtifactFactory
   ```

   When that import fails, IntelliJ compiles without dependencies and reports:

   ```text
   java: package org.springframework.boot does not exist
   ```

   Alternative fix: change `backend/.mvn/wrapper/maven-wrapper.properties` to use
   `apache-maven-3.9.11-bin.zip` instead of `3.10.2`.

4. Reload Maven:

   ```text
   Maven tool window -> Reload All Maven Projects
   ```

   Or right-click `pom.xml` -> **Maven** -> **Reload project**.

5. Select the existing **`BackendApplication`** run configuration and click Run.

   The configuration loads `backend/.env`. If you create a new one, set its env file to
   `$PROJECT_DIR$/.env` and make sure the working module is `backend`.

6. Stop the app with the red Stop button.

---

## 5. Run from the terminal

From the repository root:

```powershell
cd backend
.\mvnw.cmd -B -ntp -DskipTests compile
.\mvnw.cmd -B -ntp spring-boot:run
```

Or directly:

```powershell
.\backend\mvnw.cmd -B -ntp -f .\backend\pom.xml spring-boot:run
```

Stop with `Ctrl+C`.

To run tests:

```powershell
.\backend\mvnw.cmd -B -ntp test
```

---

## 6. Verify the app is running

Health endpoint:

```text
http://localhost:8080/actuator/health
```

Expected response:

```json
{"status":"UP","groups":["liveness","readiness"]}
```

Swagger UI:

```text
http://localhost:8080/api/v1/swagger-ui.html
```

On a fresh database, startup runs Flyway migrations `V1__identity_tenancy.sql` and
`V2__pipelines_leads.sql`, then Hibernate validates the schema.

---

## 7. Common problems

| Symptom | Cause | Fix |
| --- | --- | --- |
| `Connection to localhost:5432 refused` | Docker Desktop or the Postgres container is not running | Start Docker Desktop, then `docker compose -f infra/docker-compose.yml up -d db` |
| `password authentication failed for user "ulp"` | Credentials do not match between `.env` files and the container | Ensure `backend/.env`, `infra/.env`, and `application-local.yml` use `ulp` / `ulp-local-password`; then recreate the volume (below) |
| `java: package org.springframework.boot does not exist` | IntelliJ did not import Maven dependencies | Reload Maven with Maven 3.9.11, not the 3.10.2 wrapper; rebuild project |
| `Error in maven config parsing` in the IntelliJ log | IntelliJ 2023.3 is incompatible with Maven 3.10.2 | Set Maven home to installed 3.9.11, or pin the wrapper to 3.9.11, then reload |
| `Web server failed to start. Port 8080 was already in use.` | Another process owns port 8080 | Stop it, or change `SERVER_PORT` in `backend/.env` |
| Flyway validation fails after editing a migration | Migration checksum changed after it was applied | Use a new migration version, or recreate the local DB (below) |

Recreate the local database (destructive, local data only):

```powershell
docker compose -f infra/docker-compose.yml down -v
docker compose -f infra/docker-compose.yml up -d db
```

---

## 8. Useful commands

From the repository root:

```powershell
# Start / stop database
docker compose -f infra/docker-compose.yml up -d db
docker compose -f infra/docker-compose.yml stop db

# Remove database and volume
docker compose -f infra/docker-compose.yml down -v

# Build and test backend
.\backend\mvnw.cmd -B -ntp -f .\backend\pom.xml -DskipTests compile
.\backend\mvnw.cmd -B -ntp -f .\backend\pom.xml test
```
