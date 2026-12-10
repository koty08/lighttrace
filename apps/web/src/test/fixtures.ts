import type { Audit } from "../features/audit";

export const AUDIT_ID = "01JF3K8Z5Q9X7V2M4N6P8R0T1W";

export function pendingAudit(overrides: Partial<Audit> = {}): Audit {
  return {
    id: AUDIT_ID,
    url: "https://example.com/",
    status: "PENDING",
    requestedAt: "2026-12-10T05:32:00Z",
    measuredAt: null,
    scores: null,
    lighthouseVersion: null,
    categories: [],
    error: null,
    ...overrides,
  };
}
