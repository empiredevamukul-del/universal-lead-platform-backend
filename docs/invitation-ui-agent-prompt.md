# Prompt: Build the Invitations UI

You are implementing the invitations UI for the **Universal Lead Management Platform** frontend. Work inside the existing frontend repository and follow its framework, router, HTTP client, state/data-fetching library, form validation, component library, and naming conventions. First inspect the repo; then implement the flows below. Do **not** invent endpoints, fields, or backend features that are not listed here.

The backend is already implemented at the base URL configured in the frontend environment (local default: `http://localhost:8080`).

---

## 1. Backend rules you must respect

### Cookies and sessions
- The session is an **HttpOnly** cookie named `ULP_SESSION`, set by `POST /api/v1/auth/login` and rotated by `POST /api/v1/workspaces/{tenantId}/switch`.
- JavaScript cannot read `ULP_SESSION`. Never store a session token in local storage.
- Every API request must send cookies:
  - `fetch(url, { credentials: "include" })`
  - Axios: `withCredentials: true`

### CSRF
Every `POST`, `PUT`, `PATCH`, and `DELETE` requires the header:

```http
X-XSRF-TOKEN: <raw token>
```

The value is the **raw** token, not an XOR-masked value.

Recommended cross-origin-safe flow:
1. Call `GET /api/v1/auth/csrf` with credentials.
2. Use the `token` from the JSON response as `X-XSRF-TOKEN`.
3. If a mutation returns `403 FORBIDDEN`, fetch a fresh CSRF token and retry once.

If the frontend and API are same-origin (or proxied), you can also read the non-HttpOnly `XSRF-TOKEN` cookie. Do not rely on reading that cookie when the API is on a different origin.

### JSON and errors
Send `Content-Type: application/json`.

Error responses always have this shape:

```json
{
  "error": {
    "code": "INVITATION_NOT_FOUND",
    "message": "Invitation is invalid or expired.",
    "fieldErrors": [
      { "field": "email", "message": "must be a well-formed email address" }
    ],
    "correlationId": "uuid-or-unknown",
    "timestamp": "2026-12-05T12:00:00Z"
  }
}
```

Use `error.code` for branching and `fieldErrors` to map validation messages to form fields. Show `correlationId` in support/error messages when present.

### Roles and permissions
- Membership roles are uppercase: `OWNER`, `ADMIN`, `MANAGER`, `EMPLOYEE`.
- Only `OWNER` and `ADMIN` can invite members or change roles.
- `MANAGER` and `EMPLOYEE` can view the member list but must not see working invite/manage controls.
- `OWNER` cannot be invited. Invite role choices are `ADMIN`, `MANAGER`, `EMPLOYEE`.

---

## 2. API contract

### 2.1 Get CSRF token (public)

```bash
curl -i -c cookies.txt \
  http://localhost:8080/api/v1/auth/csrf
```

`200 OK`

```json
{ "token": "raw-csrf-token" }
```

Sets the `XSRF-TOKEN` cookie (non-HttpOnly).

---

### 2.2 Register an account (public + CSRF)

```bash
curl -i -b cookies.txt -c cookies.txt \
  -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: <raw-csrf-token>" \
  -d '{"email":"invitee@example.com","fullName":"Invitee Name","password":"at-least-12-chars"}' \
  http://localhost:8080/api/v1/auth/register
```

`201 Created`

```json
{
  "id": "user-uuid",
  "email": "invitee@example.com",
  "fullName": "Invitee Name"
}
```

Validation:
- `email`: valid email, max 254
- `fullName`: 2–160 characters
- `password`: 12–128 characters

Common errors:
- `409 EMAIL_ALREADY_REGISTERED`
- `400 VALIDATION_FAILED` with `fieldErrors`

---

### 2.3 Log in (public + CSRF)

```bash
curl -i -b cookies.txt -c cookies.txt \
  -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: <raw-csrf-token>" \
  -d '{"email":"invitee@example.com","password":"their-password"}' \
  http://localhost:8080/api/v1/auth/login
```

`200 OK` plus `Set-Cookie: ULP_SESSION=...; HttpOnly`

```json
{
  "userId": "user-uuid",
  "email": "invitee@example.com",
  "fullName": "Invitee Name",
  "activeTenantId": null,
  "workspaces": [
    {
      "id": "workspace-uuid",
      "name": "Acme Realty",
      "slug": "acme-realty",
      "role": "EMPLOYEE",
      "timezone": "Asia/Kolkata",
      "locale": "en-IN"
    }
  ],
  "csrfToken": "raw-csrf-token",
  "expiresAt": "2026-12-05T22:00:00Z",
  "workspaceRequired": false
}
```

Notes:
- `activeTenantId` is selected automatically only when the user belongs to exactly one workspace.
- `workspaceRequired: true` means the user must choose a workspace before workspace-scoped calls.
- `401 AUTHENTICATION_FAILED` means invalid email or password.

---

### 2.4 Current session (authenticated)

```bash
curl -i -b cookies.txt \
  http://localhost:8080/api/v1/auth/session
```

`200 OK` returns the same `SessionResponse` shape as login.

`401 AUTHENTICATION_REQUIRED` means signed out / expired session.

---

### 2.5 List workspace members (authenticated)

```bash
curl -i -b cookies.txt \
  http://localhost:8080/api/v1/members
```

`200 OK`

```json
[
  {
    "membershipId": "membership-uuid",
    "userId": "user-uuid",
    "email": "owner@example.com",
    "fullName": "Workspace Owner",
    "role": "OWNER",
    "status": "ACTIVE"
  }
]
```

- Only `ACTIVE` members are returned.
- **There is no endpoint to list pending invitations.** Do not build a pending-invitations list from this API. Pending information is only available in the immediate invite response.
- There are **no** resend, revoke, or delete-invitation endpoints.

---

### 2.6 Invite a registered user (authenticated + CSRF)

Only `OWNER` and `ADMIN` can call this.

```bash
curl -i -b cookies.txt -c cookies.txt \
  -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: <raw-csrf-token>" \
  -d '{"email":"invitee@example.com","role":"EMPLOYEE"}' \
  http://localhost:8080/api/v1/members
```

`201 Created`

```json
{
  "id": "invitation-uuid",
  "tenantId": "workspace-uuid",
  "email": "invitee@example.com",
  "role": "EMPLOYEE",
  "token": "64-character-raw-invitation-token",
  "expiresAt": "2026-12-08T12:00:00Z"
}
```

Rules:
- `role` must be `ADMIN`, `MANAGER`, or `EMPLOYEE`.
- The invitee **must already have an account**; otherwise `422 USER_NOT_REGISTERED`.
- A pending invite for the same workspace + email: `409 INVITATION_PENDING`.
- Already an active member: `409 ALREADY_A_MEMBER`.
- Inviting `OWNER`: `422 OWNER_INVITE_BLOCKED`.
- Invalid role: `422 INVALID_ROLE`.

The `token` is returned **once**. Build the invite link immediately:

```text
${FRONTEND_URL}/invitations/${token}
```

Offer a **Copy link** action in the success state. The token expires after 72 hours by default.

**The backend does not send emails.** Do not tell the user an email was sent.

---

### 2.7 Preview an invitation (public, no auth)

```bash
curl -i \
  http://localhost:8080/api/v1/invitations/<invitation-token>
```

`200 OK`

```json
{
  "invitationId": "invitation-uuid",
  "tenantId": "workspace-uuid",
  "workspaceName": "Acme Realty",
  "workspaceSlug": "acme-realty",
  "email": "invitee@example.com",
  "role": "EMPLOYEE",
  "expiresAt": "2026-12-08T12:00:00Z"
}
```

- No cookie or CSRF header is required.
- Invalid, expired, accepted, or revoked token: `404 INVITATION_NOT_FOUND`.

---

### 2.8 Accept an invitation by link token (authenticated + CSRF)

```bash
curl -i -b cookies.txt -c cookies.txt \
  -H "X-XSRF-TOKEN: <raw-csrf-token>" \
  -X POST \
  http://localhost:8080/api/v1/invitations/<invitation-token>/accept
```

`200 OK`

```json
{
  "membershipId": "membership-uuid",
  "userId": "user-uuid",
  "email": "invitee@example.com",
  "fullName": "Invitee Name",
  "role": "EMPLOYEE",
  "status": "ACTIVE"
}
```

Rules:
- Requires a valid `ULP_SESSION`.
- The signed-in user's email must match the invited email (case-insensitive).
- Logged out: `401 AUTHENTICATION_REQUIRED`.
- Signed in as a different email: `403 INVITATION_EMAIL_MISMATCH`.
- Already a member: `409 ALREADY_A_MEMBER`.
- Invalid/expired token: `404 INVITATION_NOT_FOUND`.
- The invitation is single-use.

Fallback body-based endpoint (same auth/CSRF/response/errors):

```bash
curl -i -b cookies.txt -c cookies.txt \
  -H "Content-Type: application/json" \
  -H "X-XSRF-TOKEN: <raw-csrf-token>" \
  -d '{"token":"<invitation-token>"}' \
  http://localhost:8080/api/v1/invitations/accept
```

Use the path-token variant for new UI.

---

### 2.9 List my workspaces (authenticated)

```bash
curl -i -b cookies.txt \
  http://localhost:8080/api/v1/workspaces
```

`200 OK` returns an array of `WorkspaceSummary`:

```json
[
  {
    "id": "workspace-uuid",
    "name": "Acme Realty",
    "slug": "acme-realty",
    "role": "EMPLOYEE",
    "timezone": "Asia/Kolkata",
    "locale": "en-IN"
  }
]
```

---

### 2.10 Switch active workspace (authenticated + CSRF, rotates session cookie)

```bash
curl -i -b cookies.txt -c cookies.txt \
  -H "X-XSRF-TOKEN: <raw-csrf-token>" \
  -X POST \
  http://localhost:8080/api/v1/workspaces/<workspace-uuid>/switch
```

`200 OK` returns a `SessionResponse` and sets a **new** `ULP_SESSION` cookie.

Notes:
- Accepting an invitation creates the membership but does **not** automatically make that workspace active.
- After accepting, call this endpoint with the `tenantId` from the preview/accept flow to enter the new workspace, then navigate to the dashboard.
- If switching fails, still show "Invitation accepted" and let the user pick the workspace from the workspace switcher.
- Do not let in-flight requests keep using the old session cookie after switching.

---

### 2.11 Logout (authenticated + CSRF)

```bash
curl -i -b cookies.txt -c cookies.txt \
  -H "X-XSRF-TOKEN: <raw-csrf-token>" \
  -X DELETE \
  http://localhost:8080/api/v1/auth/logout
```

`200 OK` with an empty body. Clears the session cookie.

---

## 3. Screens and behaviour to implement

### A. Team / Members page (authenticated)

- Fetch `GET /api/v1/members`.
- Show name, email, role, and status in a table/list. Use badges for roles.
- Show an **Invite member** button only when the current workspace role is `OWNER` or `ADMIN`.
- Invite dialog:
  - Email input.
  - Role select: `ADMIN`, `MANAGER`, `EMPLOYEE` (never `OWNER`).
  - Submit `POST /api/v1/members`.
  - Disable the submit button while the request is in flight.
  - Map `400 VALIDATION_FAILED` `fieldErrors` to inputs.
  - On `201`, replace the form with a success state showing:
    - "Invitation created"
    - The invite link
    - A **Copy link** button
    - Expiry time/countdown
    - A note: "The invitee must already have an account and must be signed in with this email address."
  - On `422 USER_NOT_REGISTERED`, show guidance and a link to registration (prefill email if supported).
  - On `409 INVITATION_PENDING` / `409 ALREADY_A_MEMBER`, show a clear message without retrying.
  - On `403 FORBIDDEN`, refresh CSRF and retry once.

Optional (only if the rest of the app already supports member management):
- Role change / deactivate via `PATCH /api/v1/members/{membershipId}` with body `{"action":"ADMIN|MANAGER|EMPLOYEE|INACTIVE"}` (auth + CSRF, OWNER/ADMIN only).

Do not add an invitation history/pending list unless the backend gains an endpoint for it.

### B. Public invitation landing page, suggested route `/invitations/:token`

- Must render without authentication.
- Read `:token` from the route. Treat an empty token as invalid.
- On mount, call `GET /api/v1/invitations/{token}`.
- States:
  - Loading: skeleton/spinner.
  - Valid: workspace name, workspace slug, invited email, role, expiry.
  - `404 INVITATION_NOT_FOUND`: friendly terminal state ("This invitation is invalid or has expired") with a link to sign in.
  - Other errors: retry action and support info.
- Determine auth state with `GET /api/v1/auth/session`:
  - `401` means signed out.
- CTAs:
  - **Signed out:** "Sign in to accept" → login with a return path to `/invitations/:token`. Also "Create an account" → registration, preselecting the invited email if supported.
  - **Signed in, email matches:** "Accept invitation" → `POST /api/v1/invitations/{token}/accept`.
  - **Signed in, email differs:** warn that the invitation is for `{invitedEmail}` but the current account is `{currentEmail}`. Offer "Sign out and switch account".
- Preserve the invitation token through login/register redirects.
- After accept:
  - Show a success state with workspace name and assigned role.
  - Offer "Open workspace" → `POST /api/v1/workspaces/{tenantId}/switch`, then navigate to the workspace dashboard.
  - If switching fails, still show success and let the user use the workspace switcher.

---

## 4. Engineering requirements

- Use the project's existing HTTP client, router, data-fetching library, form library, and design system. Do not introduce a new framework.
- Create a central API client that:
  - Sends `credentials: "include"` / `withCredentials: true`.
  - Fetches CSRF before the first mutation (and caches it in memory only).
  - On `403 FORBIDDEN`, refreshes CSRF and retries the mutation once.
  - On `401 AUTHENTICATION_REQUIRED`, clears in-memory auth state and redirects to login with `returnTo`.
- Keep TypeScript types/interfaces exactly aligned with the field names in this document, including:
  - `membershipId`, `userId`, `fullName`, `role`, `status`
  - `invitationId`, `tenantId`, `workspaceName`, `workspaceSlug`, `expiresAt`
  - `activeTenantId`, `workspaces`, `csrfToken`, `workspaceRequired`
  - `error.code`, `error.message`, `error.fieldErrors`, `error.correlationId`
- Never log or persist the raw session cookie. Avoid sending the invitation token to analytics.
- Add tests if the frontend already has a test setup:
  - Public preview renders the workspace/role.
  - Invalid token shows the expired/invalid state.
  - Signed-out accept redirects to login with the token preserved.
  - Matching-email accept calls the accept endpoint and shows success.
  - Mismatched email shows the account-switch warning.
  - Invite form validates email/role and displays the copy-link success state.

---

## 5. Error-code map for UI branching

| HTTP | Code | UI behaviour |
| --- | --- | --- |
| 400 | `VALIDATION_FAILED` | Map `fieldErrors` to inputs |
| 401 | `AUTHENTICATION_REQUIRED` | Redirect to login with `returnTo` |
| 401 | `AUTHENTICATION_FAILED` | Invalid credentials |
| 403 | `FORBIDDEN` | Refresh CSRF, retry once, then show session/permission error |
| 403 | `INVITATION_EMAIL_MISMATCH` | Wrong account; offer sign-out/switch |
| 404 | `INVITATION_NOT_FOUND` | Invalid/expired/already-used invite |
| 409 | `ALREADY_A_MEMBER` | User already belongs to the workspace |
| 409 | `INVITATION_PENDING` | Invite already pending |
| 409 | `EMAIL_ALREADY_REGISTERED` | Send to login instead |
| 422 | `USER_NOT_REGISTERED` | Ask invitee to register first |
| 422 | `OWNER_INVITE_BLOCKED` | Never offer `OWNER` as an invite role |
| 422 | `INVALID_ROLE` | Fix role selector |
| 500 | `INTERNAL_ERROR` | Show retry/support message with `correlationId` |

---

## 6. Deliverable

Implement the API client functions, types, invite-member UI, public invitation page, post-login accept flow, workspace-switch handoff, and loading/error/empty states. Verify the public preview works without a session and that the accept flow works end-to-end against the curl contract above.
