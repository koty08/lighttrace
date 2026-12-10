import { describe, expect, it } from "vitest";
import { ApiError, unwrap } from "./client";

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
