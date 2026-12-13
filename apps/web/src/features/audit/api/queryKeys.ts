export const auditKeys = {
  all: ["audits"] as const,
  detail: (id: string) => [...auditKeys.all, "detail", id] as const,
  /** 로그인한 사용자의 최근 측정 */
  history: () => [...auditKeys.all, "history"] as const,
  lighthouseAudit: (id: string, lighthouseAuditId: string) =>
    [...auditKeys.detail(id), "lighthouse-audits", lighthouseAuditId] as const,
};
