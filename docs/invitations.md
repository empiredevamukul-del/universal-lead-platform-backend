# Invitation System

This document explains how workspace invitations work in the Universal Lead Management Platform backend: the business domain, the security model, the data model, the API contract, and the exact code paths used in this repository.

It covers the current implementation as of this codebase. It is intentionally concrete so product, backend, frontend, QA, and support can all reason about the same behavior.

---

## 1. What this feature does

The invitation system lets an existing workspace member bring another person into a workspace with a specific role.

In plain terms:

1. An owner/admin invites an email address to the currently active workspace.
2. The backend creates a pending invitation and returns a one-time token.
3. The inviter shares that token as an invite link (the backend does not send email).
4. The invitee opens the link and can preview which workspace/role the invite is for.
5. The invitee signs in (or registers, then signs in) using the invited email address.
6. The invitee accepts the invitation.
7. The backend creates an active membership for that user in that workspace.
8. The invitee switches their active workspace to the invited workspace and can use it.

The feature is designed for a **multi-tenant, server-session, cookie-authenticated** SaaS application where every workspace-scoped action must be isolated by tenant.

---

## 2. Domain background

### 2.1 Core concepts

| Concept | Meaning in this system |
| --- | --- |
| **User** | A global account identified by email (`users` table). A user can exist without belonging to any workspace. |
| **Workspace / Tenant** | An isolated customer workspace (`tenants` table). Data such as leads, pipelines, members, and audit events belong to a tenant. |
| **Membership** | The link between a user and a workspace (`memberships` table). It carries the role and status (`ACTIVE`/`INACTIVE`). |
| **Active workspace** | The tenant currently selected in the user's server-side session (`sessions.active_tenant_id`). Workspace-scoped APIs use this value. |
| **Invitation** | A pending, time-limited offer for a specific email to join a specific workspace with a specific role (`invitations` table). |
| **Session** | An opaque server-side login session stored in DB; the browser only holds the opaque `ULP_SESSION` cookie. |

### 2.2 Why invitations exist

Registration creates a **user account only**. It does not create or join a workspace. A workspace is created explicitly by an authenticated user, and the creator becomes the `OWNER`.

After that, the owner/admin grows the team by inviting existing users. The invitation is the controlled handoff that:

- names the target workspace,
- names the target role,
- binds the offer to a specific email,
- expires,
- can be accepted only once,
- and produces an auditable membership.

### 2.3 Roles

Roles are defined in `DomainEnums.MembershipRole`:

- `OWNER`
- `ADMIN`
- `MANAGER`
- `EMPLOYEE`

Permission mapping is enforced by `RolePermissions` / `AuthorizationService`:

| Capability | OWNER | ADMIN | MANAGER | EMPLOYEE |
| --- | --- | --- | --- | --- |
| View members (`MEMBER_READ`) | Yes | Yes | Yes | Yes |
| Invite members (`MEMBER_INVITE`) | Yes | Yes | No | No |
| Manage roles/deactivate (`MEMBER_MANAGE`) | Yes | Yes | No | No |

Important business rules:

- `OWNER` cannot be invited. The code rejects `OWNER` with `OWNER_INVITE_BLOCKED`. Ownership transfer is treated as a separate action.
- Invite role input accepts only `ADMIN`, `MANAGER`, `EMPLOYEE`.
- A workspace must retain at least one active owner (`LAST_OWNER` protects role changes/deactivation).

### 2.4 Invitation lifecycle

An invitation row has these timestamps:

- `created_at` — when it was created.
- `expires_at` — deadline for acceptance (`created_at + app.security.invite-hours`, default 72 hours).
- `accepted_at` — set when accepted; `null` while pending.
- `revoked_at` — present in the schema/model for future revocation; no revoke API exists yet.

An invitation is **acceptable** only when:

```text
accepted_at is null
AND revoked_at is null
AND expires_at is after now
```

This is implemented by `InvitationEntity.isAcceptable(Instant now)`.

State view:

```text
                  invite()
                     |
                     v
                 [PENDING] ------------------------------+
                  |      \                               |
                  |       \ expired (time passes)         | accept()
                  |        v                              v
                  |     [EXPIRED]                     [ACCEPTED]
                  |
                  | revoked (future capability; no API now)
                  v
              [REVOKED]
```

`EXPIRED` is not stored as a status column; it is derived from `expires_at`.

---

## 3. How it works in this codebase

### 3.1 Main components

| Layer | Class | Responsibility |
| --- | --- | --- |
| API | `MemberController` | Authenticated team endpoints: list members, invite member, update member. |
| API | `InvitationController` | Invitation preview (public) and accept endpoints (authenticated). |
| API DTOs | `InviteMemberRequest`, `InvitationResponse`, `InvitationPreviewResponse`, `AcceptInvitationRequest`, `MemberResponse` | Request/response contracts. |
| Application service | `MemberApplicationService` | Business rules, token validation, membership creation, audit recording. |
| Domain | `InvitationEntity`, `MembershipEntity`, `UserAccountEntity`, `TenantEntity` | Persistence model and small domain behavior. |
| Infrastructure | `InvitationRepository`, `MembershipRepository`, `UserAccountRepository`, `TenantRepository` | Database access. |
| Security/support | `SecureTokenService` | Generates raw tokens and hashes them with SHA-256. |
| Security | `SecurityConfig` | Makes preview public; keeps accept/invite authenticated; enforces CSRF. |
| Security | `SessionAuthenticationFilter` + `CurrentContext` | Resolves cookie session and exposes current user/active tenant. |
| Audit | `AuditService` | Records `MEMBER_INVITED` and `INVITATION_ACCEPTED`. |
| Config | `application.yml` | `app.security.invite-hours: 72`. |

### 3.2 Data model

#### `invitations` table (`InvitationEntity`)

| Column | Purpose |
| --- | --- |
| `id` UUID | Invitation id. |
| `tenant_id` UUID | Workspace the invitation belongs to. |
| `email` | Invited email, normalized to lowercase. |
| `role` | Role to grant on acceptance (`ADMIN`/`MANAGER`/`EMPLOYEE`). |
| `token_hash` | SHA-256 hash of the raw token. The raw token is never stored. |
| `invited_by` UUID | User id of the inviter. |
| `created_at` | Creation time. |
| `expires_at` | Expiry time. |
| `accepted_at` | Acceptance time; null until accepted. |
| `revoked_at` | Revocation time; null (no revoke flow yet). |

Important: `token_hash` is unique. Lookup is by hash: `findByTokenHash(...)`.

#### `memberships` table (`MembershipEntity`)

Created/updated when accepting or managing members:

- `tenant_id`, `user_id` link a user to a workspace.
- `role` is the granted role.
- `status` is `ACTIVE` or `INACTIVE`.

Acceptance checks `existsByTenantIdAndUserIdAndStatus(..., ACTIVE)` to prevent duplicate active membership.

### 3.3 Token model

`SecureTokenService`:

- `generateToken()` creates 32 random bytes using `SecureRandom` and returns a 64-char lowercase hex string.
- `hash(rawValue)` returns a SHA-256 hex digest.

Why this matters:

- The raw token is effectively a password for the invitation.
- Only the raw token is useful to the invitee.
- Only the hash is stored in the DB, so a DB leak does not expose usable invitation links.
- The raw token is returned only in the `POST /api/v1/members` response body. It cannot be recovered later.

Operational consequence: if the inviter loses the token before sharing it, they cannot fetch it again. (A resend/regenerate endpoint would be needed for that; it does not exist.)

---

## 4. API flows

All mutating endpoints require CSRF (`X-XSRF-TOKEN`) and, except register/login, an authenticated session cookie (`ULP_SESSION`).

### 4.1 Invite a member

**Endpoint**

```http
POST /api/v1/members
Cookie: ULP_SESSION=...
X-XSRF-TOKEN: <raw csrf token>
Content-Type: application/json
```

**Request**

```json
{
  "email": "invitee@example.com",
  "role": "EMPLOYEE"
}
```

**Success — 201**

```json
{
  "id": "6b0f...",
  "tenantId": "f128...",
  "email": "invitee@example.com",
  "role": "EMPLOYEE",
  "token": "a3f9...64-hex-chars...",
  "expiresAt": "2026-12-08T12:00:00Z"
}
```

**What the code does (`MemberApplicationService.invite`)**

1. Requires an active workspace: `currentContext.requireActiveTenantId()`.
2. Requires the current user: `currentContext.requireUserId()`.
3. Authorizes: `MEMBER_INVITE` on the active tenant.
4. Parses role with `parseInviteRole()`:
   - trims/uppercases;
   - rejects `OWNER` (`OWNER_INVITE_BLOCKED`);
   - accepts only valid enum values, else `INVALID_ROLE`.
5. Normalizes email to lowercase trimmed.
6. Verifies invitee is already registered (`USER_NOT_REGISTERED` if not).
7. Rejects if invitee is already an active member (`ALREADY_A_MEMBER`).
8. Rejects if a pending invitation already exists for same tenant+email (`INVITATION_PENDING`).
9. Generates a raw token and hashes it.
10. Saves `InvitationEntity`.
11. Records audit `MEMBER_INVITED` on entity type `INVITATION`.
12. Returns the response including the raw token.

**Why "registered first"?**

The current product rule keeps identity simple: an invitation targets an existing account/email identity. The acceptance path binds by authenticated user email; it does not create accounts.

### 4.2 Preview an invitation

**Endpoint**

```http
GET /api/v1/invitations/{token}
```

No authentication. No CSRF.

**Success — 200**

```json
{
  "invitationId": "6b0f...",
  "tenantId": "f128...",
  "workspaceName": "Acme Realty",
  "workspaceSlug": "acme-realty",
  "email": "invitee@example.com",
  "role": "EMPLOYEE",
  "expiresAt": "2026-12-08T12:00:00Z"
}
```

**What the code does (`MemberApplicationService.previewInvitation`)**

1. Hashes the supplied token and loads the invitation by hash.
2. Rejects if missing/expired/accepted/revoked (`INVITATION_NOT_FOUND`).
3. Loads the tenant to display workspace name/slug.
4. Returns a read-only preview DTO.

**Why public?**

The invite page needs to render before the user signs in. The token itself is the secret; knowing it proves the user received the link. The response exposes only workspace name/slug, invited email, role, and expiry — enough for the invite UX, not workspace data.

Security note: invitation tokens are high-entropy (256-bit random). They should still be treated as secrets (don't log them, don't put them in analytics, prefer HTTPS).

### 4.3 Accept an invitation

Two equivalent endpoints:

```http
POST /api/v1/invitations/{token}/accept
Cookie: ULP_SESSION=...
X-XSRF-TOKEN: <raw csrf token>
```

```http
POST /api/v1/invitations/accept
Cookie: ULP_SESSION=...
X-XSRF-TOKEN: <raw csrf token>
Content-Type: application/json

{ "token": "..." }
```

Prefer the path-token form for invite-link UIs.

**Success — 200**

```json
{
  "membershipId": "a12c...",
  "userId": "77dd...",
  "email": "invitee@example.com",
  "fullName": "Invitee Name",
  "role": "EMPLOYEE",
  "status": "ACTIVE"
}
```

**What the code does (`MemberApplicationService.acceptInvitation`)**

1. Requires authenticated user (`currentContext.requireUserId()`).
2. Hashes token and loads an acceptable invitation.
3. Loads the current user record.
4. Enforces email binding:
   - if signed-in user's email != invited email (case-insensitive), reject with `INVITATION_EMAIL_MISMATCH`.
5. Rejects if the user is already an active member of that tenant (`ALREADY_A_MEMBER`).
6. Creates an `ACTIVE` `MembershipEntity` for `(tenantId, userId, role)`.
7. Marks invitation accepted (`invitation.accept(now)` sets `accepted_at`).
8. Saves both.
9. Records audit `INVITATION_ACCEPTED` on entity type `MEMBERSHIP`.
10. Returns the member response.

**Why bind to email?**

The token is delivered out of band. Email binding prevents a different logged-in user from redeeming a token that was meant for someone else.

**Why require authentication?**

Membership is attached to a real user account. The server must know which user is accepting.

### 4.4 After acceptance: entering the workspace

Acceptance creates membership but does **not** change the session's active workspace.

The invitee should then:

1. `GET /api/v1/workspaces` (or `GET /api/v1/auth/session`) to see available workspaces.
2. `POST /api/v1/workspaces/{tenantId}/switch` with CSRF.
3. Use the new `SessionResponse` and the rotated `ULP_SESSION` cookie.

`switchWorkspace` revalidates permission/membership, sets active tenant, rotates session token/cookie, and returns the session payload. This is important because workspace-scoped APIs read the active tenant from the server-side session.

Typical UI path:

```text
Open /invitations/{token}
  -> GET /api/v1/invitations/{token}          (preview)
  -> GET /api/v1/auth/session                  (am I signed in?)
  -> [if signed out] login/register
  -> POST /api/v1/invitations/{token}/accept   (accept)
  -> POST /api/v1/workspaces/{tenantId}/switch (enter workspace)
  -> navigate to dashboard
```

---

## 5. Security model

### 5.1 Authentication

- Session cookie: `ULP_SESSION`, HttpOnly, `SameSite=Lax`, path `/`.
- Server-side session record stores hashed session token and active tenant.
- `SessionAuthenticationFilter` resolves cookie, sets Spring `SecurityContext`, and sets `TenantContext`/MDC.

### 5.2 CSRF

State-changing endpoints require CSRF protection:

- Cookie: `XSRF-TOKEN` (readable by JS, not HttpOnly).
- Header: `X-XSRF-TOKEN`.
- Public bootstrap: `GET /api/v1/auth/csrf`.

This codebase uses `SpaCsrfTokenRequestHandler` (see `common/security/SpaCsrfTokenRequestHandler.java`) so SPA clients can send the raw cookie value in the header. The handler still uses XOR-masked token handling internally for BREACH protection where appropriate.

### 5.3 Authorization

- Invite/list/update members are authenticated and permission-checked.
- Preview is public by URL token but only returns limited data.
- Accept is authenticated and additionally email-bound.

### 5.4 Tenant isolation

- Invite is created for `currentContext.requireActiveTenantId()` — the inviter's active workspace, not a tenant id supplied by the client.
- Membership is created for `invitation.getTenantId()` from the stored invitation.
- No endpoint accepts a tenant id for invite creation.

### 5.5 Audit

`AuditService` records:

- `MEMBER_INVITED` (tenant = active tenant, actor = inviter, entity = invitation)
- `INVITATION_ACCEPTED` (tenant = invitation tenant, actor = accepting user, entity = membership)
- `MEMBER_ROLE_CHANGED` / `MEMBER_DEACTIVATED` for member management

Audit metadata is intentionally small (e.g. role), not sensitive token material.

---

## 6. Error cases

| HTTP | Code | When |
| --- | --- | --- |
| 400 | `VALIDATION_FAILED` | Invalid request body (bad email, missing role/token). |
| 400 | `WORKSPACE_REQUIRED` | Inviter has no active workspace selected. |
| 401 | `AUTHENTICATION_REQUIRED` | Missing/invalid session for protected endpoint. |
| 403 | `FORBIDDEN` | Missing permission or CSRF failure. |
| 403 | `INVITATION_EMAIL_MISMATCH` | Logged-in user email does not match invited email. |
| 404 | `INVITATION_NOT_FOUND` | Token unknown, expired, accepted, revoked, or tenant missing during preview. |
| 409 | `ALREADY_A_MEMBER` | Invitee is already active in workspace, or accepter already joined. |
| 409 | `INVITATION_PENDING` | A pending invite already exists for that tenant+email. |
| 409 | `LAST_OWNER` | Attempt to demote/deactivate the last active owner. |
| 422 | `USER_NOT_REGISTERED` | Invitee email has no account. |
| 422 | `OWNER_INVITE_BLOCKED` | Attempt to invite OWNER role. |
| 422 | `INVALID_ROLE` | Role not one of ADMIN/MANAGER/EMPLOYEE. |
| 422 | `SELF_CHANGE_BLOCKED` | Member tries to change own role via member update endpoint. |

Error response shape:

```json
{
  "error": {
    "code": "...",
    "message": "...",
    "fieldErrors": [],
    "correlationId": "...",
    "timestamp": "..."
  }
}
```

---

## 7. Configuration

`src/main/resources/application.yml`:

```yaml
app:
  security:
    invite-hours: 72
    cookie-name: ULP_SESSION
    session-hours: 12
    secure-cookie: false
  cors:
    allowed-origins: ${APP_ALLOWED_ORIGINS:${APP_BASE_URL:http://localhost:5173}}
```

- `invite-hours` controls invitation lifetime.
- `secure-cookie` should be `true` in HTTPS environments.
- CORS must allow the frontend origin when frontend and API are on different origins.

---

## 8. Current limitations / intentional gaps

These are important for product and frontend expectations:

- **No email delivery.** The inviter must copy/share the invite link.
- **No pending-invitation list endpoint.** The UI can only show the token/link immediately after creation.
- **No resend endpoint.** Lost token means creating a new invitation is not currently possible while one is pending; product may need resend/regenerate.
- **No revoke endpoint.** The data model supports `revoked_at`, but there is no API.
- **Invitee must already be registered.** There is no "invite creates account" flow.
- **Acceptance does not auto-switch workspace.** The client must call workspace switch.
- **Preview exposes invited email.** This is acceptable for a secret token link but should be treated as sensitive.
- **No rate limiting specific to invite preview/accept** is shown in this code beyond general platform controls.

---

## 9. Manual verification (local)

Use two users: inviter (owner/admin of a workspace) and invitee.

```bash
# bootstrap CSRF
curl -c cookies.txt http://localhost:8080/api/v1/auth/csrf

# login as inviter
curl -b cookies.txt -c cookies.txt -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: <csrf>" \
  -d '{"email":"owner@example.com","password":"..."}' \
  http://localhost:8080/api/v1/auth/login

# create invitation
curl -b cookies.txt -c cookies.txt -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: <csrf>" \
  -d '{"email":"invitee@example.com","role":"EMPLOYEE"}' \
  http://localhost:8080/api/v1/members

# preview as anonymous user (new shell, no cookies needed)
curl http://localhost:8080/api/v1/invitations/<token>

# login as invitee (separate cookie jar)
curl -c invitee.txt http://localhost:8080/api/v1/auth/csrf
curl -b invitee.txt -c invitee.txt -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: <csrf>" \
  -d '{"email":"invitee@example.com","password":"..."}' \
  http://localhost:8080/api/v1/auth/login

# accept
curl -b invitee.txt -c invitee.txt -H "X-XSRF-TOKEN: <csrf>" \
  -X POST http://localhost:8080/api/v1/invitations/<token>/accept

# switch to invited workspace
curl -b invitee.txt -c invitee.txt -H "X-XSRF-TOKEN: <csrf>" \
  -X POST http://localhost:8080/api/v1/workspaces/<tenantId>/switch
```

Expected outcomes:

- Preview works without auth.
- Accept fails when logged in as the wrong email.
- Accept succeeds for the invited email.
- After switch, session response contains the invited workspace as active.
- A second accept attempt fails (`INVITATION_NOT_FOUND` because it is no longer acceptable).
- An expired token fails preview/accept.

---

## 10. Related code

- `src/main/java/com/universalleads/modules/identity/api/MemberController.java`
- `src/main/java/com/universalleads/modules/identity/api/InvitationController.java`
- `src/main/java/com/universalleads/modules/identity/application/MemberApplicationService.java`
- `src/main/java/com/universalleads/modules/identity/domain/InvitationEntity.java`
- `src/main/java/com/universalleads/modules/identity/domain/MembershipEntity.java`
- `src/main/java/com/universalleads/modules/identity/infrastructure/InvitationRepository.java`
- `src/main/java/com/universalleads/modules/identity/application/SecureTokenService.java`
- `src/main/java/com/universalleads/common/config/SecurityConfig.java`
- `src/main/java/com/universalleads/common/config/OpenApiConfig.java`
- `src/main/resources/application.yml`
- `src/test/java/com/universalleads/modules/identity/application/MemberApplicationServiceTest.java`
- `src/test/java/com/universalleads/common/config/SecurityConfigTest.java`
- `src/test/java/com/universalleads/OpenApiDocsIntegrationTest.java`
