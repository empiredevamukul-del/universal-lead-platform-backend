type Role = 'OWNER' | 'ADMIN' | 'MANAGER' | 'EMPLOYEE';

const roleRank: Record<Role, number> = {
  OWNER: 4,
  ADMIN: 3,
  MANAGER: 2,
  EMPLOYEE: 1,
};

export function hasRole(role: string | undefined, minimum: Role): boolean {
  if (!role || !(role in roleRank)) {
    return false;
  }
  return roleRank[role as Role] >= roleRank[minimum];
}

export function canManageTeam(role: string | undefined): boolean {
  return hasRole(role, 'ADMIN');
}

export function canReadAudit(role: string | undefined): boolean {
  return hasRole(role, 'ADMIN');
}
