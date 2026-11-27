export interface WorkspaceSummary {
  id: string;
  name: string;
  slug: string;
  role: string;
  timezone: string;
  locale: string;
}

export interface SessionResponse {
  userId: string;
  email: string;
  fullName: string;
  activeTenantId: string | null;
  workspaces: WorkspaceSummary[];
  csrfToken: string;
  expiresAt: string;
  workspaceRequired: boolean;
}

export interface UserResponse {
  id: string;
  email: string;
  fullName: string;
}

export interface CsrfResponse {
  token: string;
}

export interface InvitationResponse {
  id: string;
  tenantId: string;
  email: string;
  role: string;
  token: string;
  expiresAt: string;
}

export interface MemberResponse {
  membershipId: string | null;
  userId: string;
  email: string;
  fullName: string;
  role: string;
  status: string;
}

export interface AuditEventResponse {
  id: string;
  tenantId: string | null;
  actorUserId: string | null;
  action: string;
  entityType: string;
  entityId: string | null;
  createdAt: string;
}

export interface PagedResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface FieldError {
  field: string;
  message: string;
}

export interface ApiErrorBody {
  code: string;
  message: string;
  fieldErrors: FieldError[];
  correlationId: string;
}
