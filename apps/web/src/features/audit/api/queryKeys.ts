export const auditKeys = {
  all: ["audits"] as const,
  detail: (id: string) => [...auditKeys.all, "detail", id] as const,
  lighthouseAudit: (id: string, lighthouseAuditId: string) =>
    [...auditKeys.detail(id), "lighthouse-audits", lighthouseAuditId] as const,
};
