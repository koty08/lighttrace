// api(Spring Boot) 호출. 요청·응답 타입은 springdoc 문서에서 생성한 schema.d.ts만 쓴다 (`pnpm gen:api`)
import createClient from "openapi-fetch";
import type { components, paths } from "./schema";

export type ProblemDetail = components["schemas"]["ProblemDetail"];

export const api = createClient<paths>({
  // 같은 출처로 요청한다 (개발 서버는 /api를 8080으로 넘긴다). jsdom에서도 Request가 만들어지게 절대 주소로 둔다
  baseUrl: window.location.origin,
  // 호출할 때마다 전역 fetch를 찾는다 (테스트에서 바꿔 끼울 수 있게)
  fetch: (request) => globalThis.fetch(request),
});

/** api가 ProblemDetail(RFC 9457)로 돌려준 에러. 화면에는 message(= detail)를 보여 준다 */
export class ApiError extends Error {
  readonly status: number;
  readonly problem: ProblemDetail | undefined;

  constructor(status: number, problem: ProblemDetail | undefined) {
    super(problem?.detail ?? `요청을 처리하지 못했습니다 (HTTP ${status})`);
    this.name = "ApiError";
    this.status = status;
    this.problem = problem;
  }

  /**
   * Bean Validation 실패 시 필드별 메시지 (예: { url: "http 또는 https 주소여야 합니다" }).
   * Spring은 ProblemDetail의 확장 필드를 최상위에 펼쳐 보내므로 `errors`는 최상위에 있다.
   * 생성 타입의 `properties` 필드는 실제 응답에 없다 (springdoc이 ProblemDetail 클래스를 그대로 옮긴 것)
   */
  get fieldErrors(): Record<string, string> {
    const errors = (this.problem as { errors?: unknown } | undefined)?.errors;
    return errors && typeof errors === "object" ? (errors as Record<string, string>) : {};
  }
}

/**
 * openapi-fetch 결과에서 data를 꺼내고, 실패면 ApiError를 던진다.
 * 성공 여부는 HTTP 상태로 판단한다. 본문 없는 성공(204 등)에서 openapi-fetch는 data를 undefined로 준다
 */
export function unwrap<T>(result: { data?: T; error?: unknown; response: Response }): T {
  if (!result.response.ok) {
    throw new ApiError(result.response.status, toProblem(result.error));
  }
  return result.data as T;
}

function toProblem(error: unknown): ProblemDetail | undefined {
  return error && typeof error === "object" ? (error as ProblemDetail) : undefined;
}
