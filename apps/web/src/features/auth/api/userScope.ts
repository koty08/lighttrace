import type { QueryClient } from "@tanstack/react-query";
import { hashKey } from "@tanstack/react-query";
import { authKeys } from "./queryKeys";

/** 로그인한 사용자마다 내용이 다른 쿼리(내 측정 기록 등)의 meta. 사용자가 바뀌면 캐시에서 지운다 */
export const PER_USER_META = { perUser: true } as const;

/**
 * 내 정보(me)가 바뀌면 PER_USER_META를 붙인 쿼리를 지운다. 로그아웃, 탈퇴, 세션 만료(401), 다른 탭에서 다른 계정으로
 * 로그인한 뒤 내 정보를 다시 받은 경우가 모두 여기로 온다. me를 고치는 곳마다 따로 지우면 하나를 빠뜨리기 쉬워 한곳에 둔다.
 * 같은 내용으로 다시 받으면 TanStack Query가 같은 객체를 유지하므로 지우지 않는다
 */
export function clearPerUserQueriesOnUserChange(queryClient: QueryClient) {
  const meHash = hashKey(authKeys.me());
  let current: unknown = queryClient.getQueryData(authKeys.me());
  return queryClient.getQueryCache().subscribe((event) => {
    if (event.type !== "updated" || event.query.queryHash !== meHash) {
      return;
    }
    const next: unknown = event.query.state.data;
    if (next === current) {
      return;
    }
    current = next;
    queryClient.removeQueries({ predicate: (query) => query.meta?.perUser === true });
  });
}
