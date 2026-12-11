import { afterEach, describe, expect, it } from "vitest";
import { mockApi } from "../../test/api";
import { ApiError, CSRF_COOKIE, CSRF_HEADER, api, unwrap } from "./client";

function setCsrfCookie(value: string) {
  document.cookie = `${CSRF_COOKIE}=${value}; path=/`;
}

describe("csrf header", () => {
  afterEach(() => {
    document.cookie = `${CSRF_COOKIE}=; path=/; expires=Thu, 01 Jan 1970 00:00:00 GMT`;
  });

  it("sends the cookie value as a header on state-changing requests", async () => {
    setCsrfCookie("token-1");
    const fetch = mockApi(() => ({ id: "a" }));

    await api.POST("/api/v1/audits", { body: { url: "https://example.com" } });

    const request = fetch.mock.calls[0]![0] as Request;
    expect(request.headers.get(CSRF_HEADER)).toBe("token-1");
  });

  it("does not send the header on reads", async () => {
    setCsrfCookie("token-1");
    const fetch = mockApi(() => ({}));

    await api.GET("/api/v1/auth/providers");

    expect((fetch.mock.calls[0]![0] as Request).headers.has(CSRF_HEADER)).toBe(false);
  });

  it("fetches the cookie first when the browser has none yet", async () => {
    const fetch = mockApi((method, path) => {
      if (method === "GET" && path === "/api/v1/auth/csrf") {
        // 실제로는 api 응답의 Set-Cookie가 쿠키를 만든다
        setCsrfCookie("token-2");
        return new Response(null, { status: 204 });
      }
      return { id: "a" };
    });

    await api.POST("/api/v1/audits", { body: { url: "https://example.com" } });

    const [first, second] = fetch.mock.calls.map(([input]) => input as Request);
    expect(new URL(first!.url).pathname).toBe("/api/v1/auth/csrf");
    expect(second!.method).toBe("POST");
    expect(second!.headers.get(CSRF_HEADER)).toBe("token-2");
  });
});

describe("unwrap", () => {
  it("returns data of a successful response", () => {
    expect(unwrap({ data: { id: "a" }, response: new Response() })).toEqual({ id: "a" });
  });

  it("treats a successful response without a body (204) as success", () => {
    expect(
      unwrap({ data: undefined, response: new Response(null, { status: 204 }) }),
    ).toBeUndefined();
  });

  it("throws ApiError carrying the ProblemDetail detail and field errors", () => {
    const run = () =>
      unwrap({
        error: {
          status: 400,
          detail: "요청 값이 올바르지 않습니다",
          errors: { url: "http 또는 https 주소여야 합니다" },
        },
        response: new Response(null, { status: 400 }),
      });

    expect(run).toThrow(ApiError);
    try {
      run();
    } catch (error) {
      const apiError = error as ApiError;
      expect(apiError.status).toBe(400);
      expect(apiError.message).toBe("요청 값이 올바르지 않습니다");
      expect(apiError.fieldErrors).toEqual({ url: "http 또는 https 주소여야 합니다" });
    }
  });

  it("falls back to a generic message when the error body is not a ProblemDetail", () => {
    expect(() => unwrap({ error: "", response: new Response(null, { status: 502 }) })).toThrow(
      "요청을 처리하지 못했습니다 (HTTP 502)",
    );
  });
});
