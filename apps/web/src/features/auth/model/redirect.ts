import { z } from "zod";

/** api의 LoginRedirect와 같은 길이 제한 */
const MAX_REDIRECT_LENGTH = 2048;

/**
 * 로그인 뒤 돌아갈 web 경로. 같은 출처의 경로만 받는다(api의 LoginRedirect와 같은 기준):
 * `/`로 시작하고, `//`(다른 호스트)로 시작하지 않으며, `\`와 제어 문자가 없다
 */
export function isSafeRedirect(value: string): boolean {
  return (
    value.length <= MAX_REDIRECT_LENGTH &&
    value.startsWith("/") &&
    !value.startsWith("//") &&
    !value.includes("\\") &&
    // eslint-disable-next-line no-control-regex -- 제어 문자를 찾는 것이 목적이다
    !/[\u0000-\u001f\u007f]/.test(value)
  );
}

/** 안전하지 않은 값은 버린다(돌아갈 곳 없이 로그인한다) */
export const redirectSchema = z.string().refine(isSafeRedirect).optional().catch(undefined);

/** 로그인을 시작하는 api 주소. 페이지 이동이라 router가 아니라 브라우저가 연다 */
export function loginStartHref(providerId: string, redirect: string | undefined): string {
  const path = `/api/v1/auth/login/${encodeURIComponent(providerId)}`;
  return redirect ? `${path}?${new URLSearchParams({ redirect }).toString()}` : path;
}
