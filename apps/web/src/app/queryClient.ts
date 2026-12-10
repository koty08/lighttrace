import { QueryClient } from "@tanstack/react-query";
import { ApiError } from "../shared/api/client";

/** 실패한 조회를 다시 시도하는 최대 횟수 (네트워크 오류, 5xx) */
export const MAX_QUERY_RETRIES = 2;

/** 4xx는 다시 시도해도 결과가 같으므로(없는 측정, 잘못된 요청) 바로 실패로 보여 준다 */
export function shouldRetryQuery(failureCount: number, error: unknown): boolean {
  if (error instanceof ApiError && error.status < 500) {
    return false;
  }
  return failureCount < MAX_QUERY_RETRIES;
}

export function createQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: shouldRetryQuery },
    },
  });
}
