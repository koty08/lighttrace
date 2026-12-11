import type { Audit } from "../features/audit";
import { COMPLETED_AUDIT } from "./data/reports";

export {
  COMPLETED_AUDIT,
  LCP_BREAKDOWN_DETAIL,
  LCP_DETAIL,
  LINK_NAME_DETAIL,
  RENDER_BLOCKING_DETAIL,
  SPEED_INDEX_DETAIL,
} from "./data/reports";

export const AUDIT_ID = COMPLETED_AUDIT.id;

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

export function failedAudit(overrides: Partial<Audit> = {}): Audit {
  return pendingAudit({
    status: "FAILED",
    measuredAt: "2026-12-10T05:33:10Z",
    error: {
      code: "ERRORED_DOCUMENT_REQUEST",
      message:
        "Lighthouse에서 사용자가 요청한 페이지를 안정적으로 로드할 수 없습니다. (상태 코드: 500)",
    },
    ...overrides,
  });
}
