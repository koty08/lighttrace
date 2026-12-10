import { describe, expect, it } from "vitest";
import { ApiError } from "../shared/api/client";
import { createQueryClient, MAX_QUERY_RETRIES, shouldRetryQuery } from "./queryClient";

describe("shouldRetryQuery", () => {
  it.each([400, 404])("does not retry a %i response", (status) => {
    expect(shouldRetryQuery(0, new ApiError(status, { status, detail: "x" }))).toBe(false);
  });

  it("retries server errors and network failures up to the limit", () => {
    const serverError = new ApiError(503, undefined);
    expect(shouldRetryQuery(0, serverError)).toBe(true);
    expect(shouldRetryQuery(MAX_QUERY_RETRIES - 1, new TypeError("Failed to fetch"))).toBe(true);
    expect(shouldRetryQuery(MAX_QUERY_RETRIES, serverError)).toBe(false);
  });

  it("is the default retry policy of the app query client", () => {
    expect(createQueryClient().getDefaultOptions().queries?.retry).toBe(shouldRetryQuery);
  });
});
