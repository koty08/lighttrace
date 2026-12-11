import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { AUDIT_ID, pendingAudit } from "../test/fixtures";
import { mockApi } from "../test/api";
import { renderRoute } from "../test/render";

describe("routes", () => {
  it("renders the audit request page at the root", async () => {
    renderRoute("/");

    expect(
      await screen.findByRole("heading", { level: 1, name: "측정할 주소" }),
    ).toBeInTheDocument();
  });

  it("loads the audit before rendering its page", async () => {
    const fetch = mockApi((method, path) =>
      method === "GET" && path === `/api/v1/audits/${AUDIT_ID}` ? pendingAudit() : undefined,
    );

    renderRoute(`/audits/${AUDIT_ID}`);

    expect(
      await screen.findByRole("heading", { level: 1, name: "https://example.com/ 측정 리포트" }),
    ).toBeInTheDocument();
    expect(fetch).toHaveBeenCalledTimes(1);
  });

  it("renders the not-found page for unknown paths", async () => {
    renderRoute("/no-such-page");

    expect(
      await screen.findByRole("heading", { level: 1, name: "페이지를 찾을 수 없습니다" }),
    ).toBeInTheDocument();
  });
});
