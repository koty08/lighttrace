// 단위 테스트에서 api 응답을 고정한다. 전역 fetch를 바꾸고, setup.ts가 테스트마다 되돌린다
import { vi } from "vitest";
import type { MockInstance } from "vitest";

const apiMocks: MockInstance[] = [];

/** mockApi로 바꾼 fetch를 되돌린다. setup.ts가 테스트마다 부른다 */
export function restoreApiMocks() {
  apiMocks.splice(0).forEach((mock) => mock.mockRestore());
}

/** api 응답을 고정한다. handler가 undefined를 돌려주면 404 ProblemDetail. 테스트가 끝나면 자동으로 되돌린다 */
export function mockApi(handler: (method: string, path: string) => unknown) {
  const mock = vi.spyOn(globalThis, "fetch").mockImplementation(async (input) => {
    const request = input instanceof Request ? input : new Request(input);
    const { pathname } = new URL(request.url);
    const body = handler(request.method, pathname);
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
