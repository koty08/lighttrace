import { describe, expect, it } from "vitest";
import { isSafeRedirect, loginStartHref } from "./redirect";

describe("isSafeRedirect", () => {
  it.each([
    "/",
    "/audits/01JF3K8Z5Q9X7V2M4N6P8R0T1W?category=performance",
    "/?url=https%3A%2F%2Fexample.com",
  ])("accepts a same-origin path %s", (value) => expect(isSafeRedirect(value)).toBe(true));

  it.each([
    "https://evil.example",
    "//evil.example",
    "/\\evil.example",
    "audits",
    "/audits\n",
    `/${"a".repeat(2048)}`,
  ])("rejects %j", (value) => expect(isSafeRedirect(value)).toBe(false));
});

describe("loginStartHref", () => {
  it("passes where to return as a query parameter", () => {
    expect(loginStartHref("github", "/?url=https://example.com")).toBe(
      "/api/v1/auth/login/github?redirect=%2F%3Furl%3Dhttps%3A%2F%2Fexample.com",
    );
    expect(loginStartHref("google", undefined)).toBe("/api/v1/auth/login/google");
  });
});
