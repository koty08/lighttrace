import { queryOptions } from "@tanstack/react-query";
import { api, unwrap } from "../../../shared/api/client";
import type { components } from "../../../shared/api/schema";
import { auditKeys } from "./queryKeys";

export type Audit = components["schemas"]["AuditResponse"];
export type LighthouseAudit = components["schemas"]["LighthouseAuditResponse"];

/** 측정이 끝나지 않은 동안(PENDING) 다시 조회하는 간격. 측정은 보통 1~3분 걸린다 */
export const PENDING_POLL_INTERVAL_MS = 3000;

export function auditQueryOptions(id: string) {
  return queryOptions({
    queryKey: auditKeys.detail(id),
    queryFn: async ({ signal }) =>
      unwrap(await api.GET("/api/v1/audits/{id}", { params: { path: { id } }, signal })),
    refetchInterval: (query) => pollInterval(query.state.data),
  });
}

/** PENDING이면 폴링하고, COMPLETED·FAILED가 되면 멈춘다 */
export function pollInterval(audit: Audit | undefined): number | false {
  return audit?.status === "PENDING" ? PENDING_POLL_INTERVAL_MS : false;
}

/** 감점 장부에서 펼친 audit 하나의 위반 요소와 details 표. 측정이 끝난 뒤에는 바뀌지 않는다 */
export function lighthouseAuditQueryOptions(id: string, lighthouseAuditId: string) {
  return queryOptions({
    queryKey: auditKeys.lighthouseAudit(id, lighthouseAuditId),
    queryFn: async ({ signal }) =>
      unwrap(
        await api.GET("/api/v1/audits/{id}/lighthouse-audits/{lighthouseAuditId}", {
          params: { path: { id, lighthouseAuditId } },
          signal,
        }),
      ),
    staleTime: Infinity,
  });
}
