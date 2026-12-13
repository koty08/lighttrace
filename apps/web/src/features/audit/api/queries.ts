import { queryOptions } from "@tanstack/react-query";
import { authKeys, PER_USER_META } from "../../auth";
import { api, unwrap } from "../../../shared/api/client";
import type { components } from "../../../shared/api/schema";
import { isUnauthorized } from "./errors";
import { auditKeys } from "./queryKeys";

export type Audit = components["schemas"]["AuditResponse"];
export type AuditHistoryItem = components["schemas"]["AuditHistoryResponse"];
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

/**
 * 로그인한 사용자의 최근 측정(최대 20건). 측정 중인 것이 있으면 폴링한다. 로그인했을 때만 부른다.
 * 화면을 띄워 둔 사이 세션이 끝났으면(401) 로그인하지 않은 상태로 바꿔, 화면이 로그인 전 모습으로 돌아간다
 */
export const auditHistoryQueryOptions = queryOptions({
  queryKey: auditKeys.history(),
  // 로그아웃하거나 다른 계정으로 바뀌면 지운다. 앞사람의 기록이 다음 사람에게 보이지 않게 한다
  meta: PER_USER_META,
  queryFn: async ({ client, signal }) => {
    try {
      return unwrap(await api.GET("/api/v1/me/audits", { signal }));
    } catch (error) {
      if (isUnauthorized(error)) {
        client.setQueryData(authKeys.me(), null);
      }
      throw error;
    }
  },
  refetchInterval: (query) =>
    query.state.data?.some((audit) => audit.status === "PENDING")
      ? PENDING_POLL_INTERVAL_MS
      : false,
  // 측정 요청 화면의 loader가 기다리므로 다시 시도하지 않는다. 실패하면 표 자리에서 다시 불러올 수 있다
  retry: false,
  // loader가 받은 직후 화면이 뜨면서 한 번 더 조회하지 않을 만큼만 둔다
  staleTime: 5_000,
});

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
