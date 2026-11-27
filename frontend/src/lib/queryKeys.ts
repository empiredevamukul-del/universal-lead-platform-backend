export const queryKeys = {
  session: ['session'] as const,
  csrf: ['csrf'] as const,
  workspaces: ['workspaces'] as const,
  members: (tenantId: string) => ['members', tenantId] as const,
  audit: (tenantId: string, page: number) => ['audit', tenantId, page] as const,
};
