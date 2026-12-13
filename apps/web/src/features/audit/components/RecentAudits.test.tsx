import {
  createMemoryHistory,
  createRootRoute,
  createRoute,
  createRouter,
  RouterProvider,
} from "@tanstack/react-router";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { describe, expect, it } from "vitest";
import type { AuditHistoryItem } from "../api/queries";
import { RecentAudits } from "./RecentAudits";

const AUDITS: AuditHistoryItem[] = [
  {
    id: "01JF3K8Z5Q9X7V2M4N6P8R0T1W",
    url: "https://www.naver.com",
    requestedAt: "2026-12-10T09:58:37Z",
    status: "COMPLETED",
    accessibilityScore: 0.85,
    performanceScore: 0.56,
    errorCode: null,
  },
  {
    id: "01JF3K8Z5Q9X7V2M4N6P8R0T2X",
    url: "https://github.com",
    requestedAt: "2026-12-10T08:12:00Z",
    status: "COMPLETED",
    accessibilityScore: 0.92,
    performanceScore: null,
    errorCode: null,
  },
  {
    id: "01JF3K8Z5Q9X7V2M4N6P8R0T3Y",
    url: "https://intranet.example.kr",
    requestedAt: "2026-12-09T06:20:00Z",
    status: "FAILED",
    accessibilityScore: null,
    performanceScore: null,
    errorCode: "ERRORED_DOCUMENT_REQUEST",
  },
  {
    id: "01JF3K8Z5Q9X7V2M4N6P8R0T4Z",
    url: "https://www.gov.kr",
    requestedAt: "2026-12-09T05:02:00Z",
    status: "PENDING",
    accessibilityScore: null,
    performanceScore: null,
    errorCode: null,
  },
];

function Harness({ initial }: { initial: AuditHistoryItem[] }) {
  const [audits, setAudits] = useState(initial);
  return (
    <RecentAudits
      audits={audits}
      isLoading={false}
      onRetry={() => {}}
      removeError={null}
      onRemove={(id) => setAudits((all) => all.filter((audit) => audit.id !== id))}
    />
  );
}

/** 리포트 링크가 실제 경로로 만들어지도록 최소 라우터 안에서 그린다 */
function renderTable(initial: AuditHistoryItem[]) {
  const root = createRootRoute({ component: () => <Harness initial={initial} /> });
  const report = createRoute({ getParentRoute: () => root, path: "/audits/$auditId" });
  const router = createRouter({
    routeTree: root.addChildren([report]),
    history: createMemoryHistory({ initialEntries: ["/"] }),
  });
  render(<RouterProvider router={router} />);
}

function rowTexts(table: HTMLElement) {
  return within(table)
    .getAllByRole("row")
    .slice(1)
    .map((row) =>
      within(row)
        .getAllByRole("cell")
        .map((cell) => cell.textContent),
    );
}

describe("RecentAudits", () => {
  it("shows scores with grade words, failures, and audits still being measured", async () => {
    renderTable(AUDITS);

    const table = await screen.findByRole("table", { name: /최근 측정/ });
    const rows = rowTexts(table);
    expect(rows[0]?.slice(2, 4)).toEqual(["85 보통", "56 보통"]);
    expect(rows[1]?.slice(2, 4)).toEqual(["92 좋음", "점수 없음"]);
    expect(rows[2]?.[2]).toBe("측정 실패");
    // 이유는 주소 아래에 적는다
    expect(rows[2]?.[0]).toMatch(/^intranet\.example\.kr.*페이지를 불러오지 못했습니다/);
    expect(rows[3]?.[2]).toBe("측정 중");
    expect(screen.getByRole("heading", { name: "최근 측정 4건" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "www.naver.com" })).toHaveAttribute(
      "href",
      "/audits/01JF3K8Z5Q9X7V2M4N6P8R0T1W",
    );
  });

  it("removes a row and moves focus to the next one, then to the heading", async () => {
    const user = userEvent.setup();
    renderTable(AUDITS.slice(0, 2));

    await user.click(
      await screen.findByRole("button", {
        name: /^www\.naver\.com 2026년 12월 \d+일 .* 측정 기록 지우기$/,
      }),
    );
    expect(screen.getByRole("link", { name: "github.com" })).toHaveFocus();

    await user.click(screen.getByRole("button", { name: /^github\.com .* 측정 기록 지우기$/ }));
    expect(screen.getByRole("heading", { name: "최근 측정 0건" })).toHaveFocus();
    expect(screen.getByText(/^기록에 남은 측정이 없습니다/)).toBeInTheDocument();
  });
});
