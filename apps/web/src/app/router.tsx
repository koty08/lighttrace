import type { QueryClient } from "@tanstack/react-query";
import { createRouter } from "@tanstack/react-router";
import type { RouterHistory } from "@tanstack/react-router";
import { clearPerUserQueriesOnUserChange } from "../features/auth";
import { routeTree } from "../routeTree.gen";

export interface RouterContext {
  queryClient: QueryClient;
}

/** history를 주지 않으면 브라우저 주소를 쓴다. 테스트는 메모리 history를 넘긴다 */
export function createAppRouter(queryClient: QueryClient, history?: RouterHistory) {
  // 앱과 같은 수명이라 구독을 풀지 않는다
  clearPerUserQueriesOnUserChange(queryClient);
  return createRouter({
    routeTree,
    context: { queryClient },
    history,
    defaultPreload: "intent",
    // loader가 쓰는 데이터는 TanStack Query 캐시가 관리하므로 라우터 자체 캐시는 끈다
    defaultPreloadStaleTime: 0,
    scrollRestoration: true,
  });
}

declare module "@tanstack/react-router" {
  interface Register {
    router: ReturnType<typeof createAppRouter>;
  }
}
