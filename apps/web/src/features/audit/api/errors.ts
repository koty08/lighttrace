import { ApiError } from "../../../shared/api/client";

/** 로그인하지 않았거나 세션이 끝났다 */
export function isUnauthorized(error: unknown): boolean {
  return error instanceof ApiError && error.status === 401;
}
