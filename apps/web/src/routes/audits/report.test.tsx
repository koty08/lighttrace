import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { auditKeys } from "../../features/audit/api/queryKeys";
import { mockApi, problem } from "../../test/api";
import {
  AUDIT_ID,
  COMPLETED_AUDIT,
  failedAudit,
  LINK_NAME_DETAIL,
  pendingAudit,
  RENDER_BLOCKING_DETAIL,
} from "../../test/fixtures";
import { renderRoute } from "../../test/render";

const NEW_ID = "01JF3K9Q0000000000000000NEW";

function mockReport() {
  return mockApi((method, path) => {
    if (method === "GET" && path === `/api/v1/audits/${AUDIT_ID}`) {
      return COMPLETED_AUDIT;
    }
    if (path === `/api/v1/audits/${AUDIT_ID}/lighthouse-audits/link-name`) {
      return LINK_NAME_DETAIL;
    }
    if (path === `/api/v1/audits/${AUDIT_ID}/lighthouse-audits/render-blocking-insight`) {
      return RENDER_BLOCKING_DETAIL;
    }
    if (method === "POST" && path === "/api/v1/audits") {
      return Response.json(pendingAudit({ id: NEW_ID }), { status: 202 });
    }
    if (method === "GET" && path === `/api/v1/audits/${NEW_ID}`) {
      return pendingAudit({ id: NEW_ID });
    }
    return undefined;
  });
}

function isStamped(row: HTMLElement) {
  return row.classList.contains("ledger-stamp");
}

function rowTexts(table: HTMLElement) {
  return within(table)
    .getAllByRole("row")
    .map((row) =>
      within(row)
        .queryAllByRole("cell")
        .map((cell) => cell.textContent),
    );
}

describe("audit report", () => {
  it("shows the scores and a ledger whose balance runs from 100 down to the score", async () => {
    mockReport();
    renderRoute(`/audits/${AUDIT_ID}`);

    expect(
      await screen.findByRole("heading", { level: 1, name: "https://www.naver.com 측정 리포트" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/3회 측정 중 성능 점수가 가운데인 실행 · Lighthouse 13.7.0/),
    ).toBeInTheDocument();

    const scores = screen.getByRole("region", { name: "카테고리별 점수" });
    expect(
      within(scores)
        .getAllByRole("listitem")
        .map((item) => item.textContent),
    ).toEqual(["접근성보통85/100점감점 5건 · 통과 25개", "성능보통56/100점감점 4건 · 통과 1개"]);

    const ledger = screen.getByRole("table", { name: /접근성 감점 내역/ });
    const rows = rowTexts(ledger);
    expect(rows[1]).toEqual(["", "만점에서 시작", "", "", "", "100.0"]);
    expect(rows.slice(2, 7).map((row) => [row[4], row[5]])).toEqual([
      ["−4.5", "95.5"],
      ["−4.5", "91.0"],
      ["−3.2", "87.8"],
      ["−1.4", "86.4"],
      ["−1.4", "85.0"],
    ]);
    expect(rows[7]?.slice(3)).toEqual(["22", "−15.0", "85.0"]);
  });

  it("expands a row into its violating elements and keeps it in the link", async () => {
    mockReport();
    const user = userEvent.setup();
    const { router } = renderRoute(`/audits/${AUDIT_ID}`);

    const row = await screen.findByRole("button", {
      name: "링크에 인식 가능한 이름이 포함되어 있지 않습니다",
    });
    await user.click(row);

    expect(row).toHaveAttribute("aria-expanded", "true");
    expect(router.state.location.search).toEqual({ open: "link-name" });
    const nodes = await screen.findByRole("list", { name: "위반 요소 12개" });
    // 요소마다 axe 설명 목록이 들어 있어 바로 아래 항목만 센다
    expect(nodes.children).toHaveLength(10);
    expect(within(nodes).getAllByText("다음을 모두 고치세요")).toHaveLength(10);

    await user.click(screen.getByRole("button", { name: "나머지 2개 더 보기" }));
    expect(nodes.children).toHaveLength(12);
  });

  it("moves between deductions with J and K", async () => {
    mockReport();
    const user = userEvent.setup();
    renderRoute(`/audits/${AUDIT_ID}`);
    const table = await screen.findByRole("table", { name: /접근성 감점 내역/ });
    const toggles = within(table).getAllByRole("button");

    // 장부 밖에 포커스가 있으면 단축키로 잡지 않는다 (WCAG 2.1.4)
    await user.keyboard("j");
    expect(toggles[0]).toHaveAttribute("aria-expanded", "false");

    toggles[0]!.focus();
    await user.keyboard("j");
    expect(toggles[0]).toHaveAttribute("aria-expanded", "true");
    expect(toggles[0]).toHaveFocus();

    await user.keyboard("jk");
    expect(toggles[0]).toHaveAttribute("aria-expanded", "true");
    expect(toggles[1]).toHaveAttribute("aria-expanded", "false");
  });

  it("switches to the performance ledger with metric values and the rounding note", async () => {
    mockReport();
    const user = userEvent.setup();
    const { router } = renderRoute(`/audits/${AUDIT_ID}`);

    await user.click(await screen.findByRole("link", { name: "성능 감점 내역 4건" }));

    expect(router.state.location.search).toEqual({ category: "performance" });
    const ledger = screen.getByRole("table", { name: /성능 감점 내역/ });
    // Lighthouse displayValue는 숫자와 단위 사이에 줄바꿈 없는 공백을 쓴다
    expect(rowTexts(ledger)[2]).toEqual([
      "1",
      expect.stringMatching(/^Largest Contentful Paint12\.3\s초$/),
      expect.stringMatching(/^12\.3\s초$/),
      "−25.1",
      "74.9",
    ]);
    expect(within(ledger).getByText(/0.3점 차이는/)).toBeInTheDocument();
    // 감점 없이 통과한 지표(CLS)의 값도 현재 점수 행 아래에 남는다
    expect(within(ledger).getByText(/통과한 지표/)).toHaveTextContent(/^통과한 지표 CLS 0$/);
    expect(screen.getByRole("heading", { name: "감점 없는 개선 제안 3건" })).toBeInTheDocument();
  });

  it("restores the tab and the expanded suggestion from a shared link", async () => {
    mockReport();
    renderRoute(`/audits/${AUDIT_ID}?category=performance&open=render-blocking-insight`);

    expect(await screen.findByRole("button", { name: "렌더링 차단 요청" })).toHaveAttribute(
      "aria-expanded",
      "true",
    );
    expect(await screen.findByRole("columnheader", { name: "전송 크기" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "177.3KiB" })).toBeInTheDocument();
  });

  it("keeps the ledger frame while measuring", async () => {
    mockApi(() => pendingAudit({ requestedAt: new Date().toISOString() }));
    renderRoute(`/audits/${AUDIT_ID}`);

    // 완료 화면과 같은 탭과 열로 그려, 측정이 끝나면 칸만 채워진다
    const ledger = await screen.findByRole("table", { name: "접근성 감점 내역" });
    expect(within(ledger).getByText("측정 중")).toBeInTheDocument();
    expect(within(ledger).getByText(/보통 1~3분 걸리고/)).toBeInTheDocument();
    expect(
      within(ledger)
        .getAllByRole("columnheader")
        .map((header) => header.textContent),
    ).toEqual(["순번", "적요", "audit ID", "위반 요소", "감점", "잔액"]);
    const tabs = screen.getByRole("navigation", { name: "카테고리" });
    expect(within(tabs).getByRole("link", { name: "접근성 감점 내역" })).toHaveAttribute(
      "aria-current",
      "page",
    );
    expect(within(tabs).getByRole("link", { name: "성능 감점 내역" })).toBeInTheDocument();
  });

  it("explains a failure and measures again", async () => {
    const fetch = mockApi((method, path) => {
      if (method === "POST") {
        return Response.json(pendingAudit({ id: NEW_ID }), { status: 202 });
      }
      return path === `/api/v1/audits/${AUDIT_ID}` ? failedAudit() : pendingAudit({ id: NEW_ID });
    });
    const user = userEvent.setup();
    const { router } = renderRoute(`/audits/${AUDIT_ID}`);

    expect(
      await screen.findByText(
        "페이지를 불러오지 못했습니다. 서버가 오류 응답을 돌려줬는지 확인하세요.",
      ),
    ).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "다시 측정" }));

    await waitFor(() => expect(router.state.location.pathname).toBe(`/audits/${NEW_ID}`));
    const post = fetch.mock.calls
      .map(([input]) => input as Request)
      .find((request) => request.method === "POST");
    expect(await post?.json()).toEqual({ url: "https://example.com/" });
  });

  it("stamps the ledger only at the moment a measurement finishes", async () => {
    mockApi((method, path) =>
      method === "GET" && path === `/api/v1/audits/${AUDIT_ID}` ? pendingAudit() : undefined,
    );
    const user = userEvent.setup();
    const { queryClient } = renderRoute(`/audits/${AUDIT_ID}`);
    await screen.findByText("측정 중");

    // 폴링이 완료 결과를 받아 온 것처럼 캐시를 바꾼다
    queryClient.setQueryData(auditKeys.detail(AUDIT_ID), COMPLETED_AUDIT);
    // 측정 중 표도 같은 탭 이름을 쓰므로, 완료 장부의 캡션(잔액 설명)으로 기다린다
    const ledger = await screen.findByRole("table", { name: /마지막 잔액이 접근성 점수입니다/ });
    expect(within(ledger).getAllByRole("row").filter(isStamped)).toHaveLength(7);

    // 탭을 바꿔 다시 그려진 행은 찍지 않는다
    await user.click(screen.getByRole("link", { name: "성능 감점 내역 4건" }));
    const performance = screen.getByRole("table", { name: /성능 감점 내역/ });
    expect(within(performance).getAllByRole("row").filter(isStamped)).toHaveLength(0);
  });

  it("does not stamp a report that was already finished", async () => {
    mockReport();
    renderRoute(`/audits/${AUDIT_ID}`);

    const ledger = await screen.findByRole("table", { name: /접근성 감점 내역/ });
    expect(within(ledger).getAllByRole("row").filter(isStamped)).toHaveLength(0);
  });

  it("says so when a finished audit carries no report", async () => {
    mockApi(() => ({ ...COMPLETED_AUDIT, categories: [], lighthouseVersion: null }));
    renderRoute(`/audits/${AUDIT_ID}`);

    const ledger = await screen.findByRole("table", { name: "접근성 감점 내역" });
    expect(within(ledger).getByText("리포트 내용 없음")).toBeInTheDocument();
    expect(within(ledger).queryByText("측정 중")).not.toBeInTheDocument();
    expect(within(ledger).getByRole("button", { name: "다시 측정" })).toBeInTheDocument();
    expect(screen.getByText("리포트 내용이 없어 점수를 보여 줄 수 없습니다.")).toBeInTheDocument();
    expect(screen.getByText("측정이 끝났지만 리포트 내용이 없습니다.")).toBeInTheDocument();
    expect(screen.queryByText(/1회 측정/)).not.toBeInTheDocument();
  });

  it("explains a rounding adjustment that takes points away", async () => {
    // 성능 57점: 반올림한 감점 합계(43.7)가 100 − 57 = 43.0보다 커서 감점을 줄인다
    mockApi(() => ({
      ...COMPLETED_AUDIT,
      categories: COMPLETED_AUDIT.categories.map((category) =>
        category.id === "performance" ? { ...category, score: 0.57 } : category,
      ),
    }));
    renderRoute(`/audits/${AUDIT_ID}?category=performance`);

    const ledger = await screen.findByRole("table", { name: /성능 감점 내역/ });
    expect(
      within(ledger).getByText(/0\.7점 차이는 소수 부분이 작은 항목부터 0\.1점씩 빼 합계를/),
    ).toBeInTheDocument();
    expect(rowTexts(ledger).at(-2)?.at(-1)).toBe("57.0");
  });

  it("shows why measuring again was refused", async () => {
    mockApi((method) =>
      method === "POST"
        ? problem(400, "요청 값이 올바르지 않습니다", {
            errors: { url: "주소의 호스트를 찾을 수 없습니다" },
          })
        : failedAudit(),
    );
    const user = userEvent.setup();
    renderRoute(`/audits/${AUDIT_ID}`);

    await user.click(await screen.findByRole("button", { name: "다시 측정" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("주소의 호스트를 찾을 수 없습니다");
  });

  it("puts the page title back when leaving the report", async () => {
    // 앱에서는 index.html의 <title>이 시작 제목이다. jsdom에는 없으므로 직접 둔다
    document.title = "LightTrace";
    mockReport();
    const { router } = renderRoute(`/audits/${AUDIT_ID}`);
    await screen.findByRole("table", { name: /접근성 감점 내역/ });
    expect(document.title).toBe("www.naver.com 측정 리포트 · LightTrace");

    await router.navigate({ to: "/" });

    await waitFor(() => expect(document.title).toBe("LightTrace"));
  });

  it("shows the ProblemDetail message when the audit does not exist", async () => {
    mockApi(() => problem(404, `측정을 찾을 수 없습니다: ${AUDIT_ID}`));
    renderRoute(`/audits/${AUDIT_ID}`);

    expect(
      await screen.findByRole("heading", { level: 1, name: "측정을 찾을 수 없습니다" }),
    ).toBeInTheDocument();
    expect(screen.getByText(`측정을 찾을 수 없습니다: ${AUDIT_ID}`)).toBeInTheDocument();
  });
});

describe("top bar audit form", () => {
  it("rejects a value that is not a web address", async () => {
    mockReport();
    const user = userEvent.setup();
    renderRoute(`/audits/${AUDIT_ID}`);

    const input = await screen.findByRole("textbox", { name: "측정할 주소" });
    await user.type(input, "not a url");
    await user.click(screen.getByRole("button", { name: "측정하기" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "http 또는 https로 시작하는 웹 주소를 입력하세요",
    );
    expect(input).toHaveAttribute("aria-invalid", "true");
  });

  it("adds https to a bare host and opens the new report", async () => {
    const fetch = mockReport();
    const user = userEvent.setup();
    const { router } = renderRoute(`/audits/${AUDIT_ID}`);

    await user.type(await screen.findByRole("textbox", { name: "측정할 주소" }), "example.com");
    await user.click(screen.getByRole("button", { name: "측정하기" }));

    await waitFor(() => expect(router.state.location.pathname).toBe(`/audits/${NEW_ID}`));
    const post = fetch.mock.calls
      .map(([input]) => input as Request)
      .find((request) => request.method === "POST");
    expect(await post?.json()).toEqual({ url: "https://example.com" });
  });

  it("shows the server's field error", async () => {
    mockApi((method) =>
      method === "POST"
        ? problem(400, "요청 값이 올바르지 않습니다", {
            errors: { url: "사설 IP 대역으로 연결되는 주소는 측정할 수 없습니다" },
          })
        : COMPLETED_AUDIT,
    );
    const user = userEvent.setup();
    renderRoute(`/audits/${AUDIT_ID}`);

    await user.type(await screen.findByRole("textbox", { name: "측정할 주소" }), "http://10.0.0.1");
    await user.click(screen.getByRole("button", { name: "측정하기" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "사설 IP 대역으로 연결되는 주소는 측정할 수 없습니다",
    );
  });
});
