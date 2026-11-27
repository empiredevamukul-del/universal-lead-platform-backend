import { describe, expect, it } from 'vitest';
import { canManageTeam, canReadAudit, hasRole } from './permissions';

describe('UI role gates', () => {
  it('grants team management to owners and admins only', () => {
    expect(canManageTeam('OWNER')).toBe(true);
    expect(canManageTeam('ADMIN')).toBe(true);
    expect(canManageTeam('MANAGER')).toBe(false);
  });

  it('grants audit access to owners and admins only', () => {
    expect(canReadAudit('OWNER')).toBe(true);
    expect(canReadAudit('EMPLOYEE')).toBe(false);
  });

  it('denies access for unknown or missing roles', () => {
    expect(hasRole(undefined, 'EMPLOYEE')).toBe(false);
    expect(hasRole('GUEST', 'EMPLOYEE')).toBe(false);
  });
});
