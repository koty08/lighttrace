// 단위 테스트에서 api 응답을 고정한다. 전역 fetch를 바꾸고, setup.ts가 테스트마다 되돌린다
import { vi } from "vitest";
import type { MockInstance } from "vitest";
import type { Me } from "../features/auth";

const apiMocks: MockInstance[] = [];

/** mockApi로 바꾼 fetch를 되돌린다. setup.ts가 테스트마다 부른다 */
export function restoreApiMocks() {
  apiMocks.splice(0).forEach((mock) => mock.mockRestore());
}

interface MockApiOptions {
  /** 로그인한 사용자. 주지 않으면 로그인하지 않은 상태(GET /api/v1/me가 401)다 */
  me?: Me;
}

/**
 * api 응답을 고정한다. handler가 undefined를 돌려주면 404 ProblemDetail. 내 정보(GET /api/v1/me)는 handler에 묻지 않고
 * options.me로 정한다. 로그인했는데 handler가 최근 측정(GET /api/v1/me/audits)을 정하지 않으면 빈 목록이다. 테스트가 끝나면 자동으로 되돌린다
 */
export function mockApi(
  handler: (method: string, path: string) => unknown,
  options: MockApiOptions = {},
) {
  const mock = vi.spyOn(globalThis, "fetch").mockImplementation(async (input) => {
    const request = input instanceof Request ? input : new Request(input);
    const { pathname } = new URL(request.url);
    if (request.method === "GET" && pathname === "/api/v1/me") {
      return options.me ? Response.json(options.me) : problem(401, "로그인이 필요합니다");
    }
    // handler가 Promise를 돌려주면 그것이 끝날 때 응답한다 (늦게 오는 응답을 흉내 낸다)
    let body: unknown = await handler(request.method, pathname);
    if (
      body === undefined &&
      options.me &&
      request.method === "GET" &&
      pathname === "/api/v1/me/audits"
    ) {
      body = [];
    }
    if (body === undefined) {
      return problem(404, `없는 경로: ${pathname}`);
    }
    if (body instanceof Response) {
      return body;
    }
    return Response.json(body);
  });
  apiMocks.push(mock);
  return mock;
}

export function problem(status: number, detail: string, extra: Record<string, unknown> = {}) {
  return new Response(JSON.stringify({ status, detail, ...extra }), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}
