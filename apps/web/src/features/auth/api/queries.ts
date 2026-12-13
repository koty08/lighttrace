import { queryOptions, useQuery } from "@tanstack/react-query";
import { api, ApiError, unwrap } from "../../../shared/api/client";
import type { components } from "../../../shared/api/schema";
import { authKeys } from "./queryKeys";

export type Me = components["schemas"]["MeResponse"];
export type LoginProvider = components["schemas"]["LoginProviderResponse"];

/**
 * 로그인한 사용자. 로그인하지 않았으면(401) null이다.
 * 로그인 상태가 바뀌는 곳(로그아웃, 탈퇴, 측정 요청·최근 측정 조회·기록 지우기의 401)은 이 캐시를 직접 고친다.
 * 이 캐시가 바뀌면 사용자별 쿼리는 지워진다(clearPerUserQueriesOnUserChange)
 */
export const meQueryOptions = queryOptions({
  queryKey: authKeys.me(),
  queryFn: async ({ signal }): Promise<Me | null> => {
    try {
      return unwrap(await api.GET("/api/v1/me", { signal }));
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        return null;
      }
      throw error;
    }
  },
  // 앱을 열 때마다 루트 loader가 기다리므로 실패해도 다시 시도하지 않는다. 실패하면 로그인하지 않은 것으로 그린다
  retry: false,
  staleTime: 60_000,
});

/**
 * 로그인한 사용자, 로그인하지 않았으면 null. 루트 loader가 미리 불러 둔다.
 * 내 정보를 받지 못해도(api가 내려가 있는 등) 화면 전체를 오류로 만들지 않고 로그인하지 않은 것으로 본다.
 * 그래서 useSuspenseQuery 대신 useQuery를 쓴다
 */
export function useMe(): Me | null {
  return useQuery(meQueryOptions).data ?? null;
}

/** 로그인할 수 있는 공급자. 키를 설정한 공급자만 온다 */
export const providersQueryOptions = queryOptions({
  queryKey: authKeys.providers(),
  queryFn: async ({ signal }) => unwrap(await api.GET("/api/v1/auth/providers", { signal })),
  staleTime: Infinity,
});
