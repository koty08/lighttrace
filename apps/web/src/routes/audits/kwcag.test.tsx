import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { mockApi } from "../../test/api";
import { AUDIT_ID, COMPLETED_AUDIT, LINK_NAME_DETAIL, pendingAudit } from "../../test/fixtures";
import type { Audit } from "../../features/audit";
import { renderRoute } from "../../test/render";

function mockReport(audit: Audit = COMPLETED_AUDIT) {
  return mockApi((method, path) => {
    if (method === "GET" && path === `/api/v1/audits/${AUDIT_ID}`) {
      return audit;
    }
    if (path === `/api/v1/audits/${AUDIT_ID}/lighthouse-audits/link-name`) {
      return LINK_NAME_DETAIL;
    }
    return undefined;
  });
}

/**
 * 장부 행의 KWCAG 칸(셋째 칸). jsdom은 CSS를 적용하지 않아, 좁은 화면에서만 보이는 적요 아래 줄의 링크도
 * 함께 있으므로 칸으로 범위를 좁힌다
 */
function kwcagCell(rowButton: HTMLElement): HTMLElement {
  return within(rowButton.closest("tr")!).getAllByRole("cell")[2]!;
}

/** 검사항목 표에서 번호로 행을 찾는다 */
function itemRow(table: HTMLElement, id: string): HTMLElement {
  const row = within(table)
    .getAllByRole("row")
    .find((candidate) => within(candidate).queryAllByRole("cell")[0]?.textContent === id);
  if (!row) {
    throw new Error(`검사항목 ${id} 행이 없습니다`);
  }
  return row;
}

describe("KWCAG on the report", () => {
  it("puts KWCAG items next to each accessibility deduction", async () => {
    mockReport();
    renderRoute(`/audits/${AUDIT_ID}`);

    const ledger = await screen.findByRole("table", { name: /접근성 감점 내역/ });
    const linkName = kwcagCell(screen.getByRole("button", { name: "링크의 이름 제공" }));
    expect(
      within(linkName)
        .getAllByRole("link")
        .map((link) => link.getAttribute("href")),
    ).toEqual([
      `/audits/${AUDIT_ID}?category=kwcag&open=6.4.3`,
      `/audits/${AUDIT_ID}?category=kwcag&open=5.1.1`,
    ]);
    // 참고 관계는 번호 옆에 적고, 잇는 검사항목이 없으면 사유를 적는다
    const heading = kwcagCell(screen.getByRole("button", { name: /제목 단계를 건너뛰지 않고/ }));
    expect(within(heading).getByRole("link", { name: /6\.4\.2/ })).toBeInTheDocument();
    expect(within(heading).getByText("참고")).toBeInTheDocument();
    const viewport = kwcagCell(screen.getByRole("button", { name: "화면 확대 막지 않기" }));
    expect(within(viewport).getByText("대응 항목 없음")).toBeInTheDocument();
    expect(within(ledger).getAllByRole("columnheader")[2]).toHaveTextContent("KWCAG");
  });

  it("opens the KWCAG item from its number in the ledger", async () => {
    mockReport();
    const user = userEvent.setup();
    const { router } = renderRoute(`/audits/${AUDIT_ID}`);

    const row = kwcagCell(await screen.findByRole("button", { name: "링크의 이름 제공" }));
    await user.click(within(row).getByRole("link", { name: /6\.4\.3/ }));

    expect(router.state.location.search).toEqual({ category: "kwcag", open: "6.4.3" });
    const item = await screen.findByRole("button", { name: "적절한 링크 텍스트" });
    expect(item).toHaveAttribute("aria-expanded", "true");
    // 누른 링크가 사라졌으니 펼친 검사항목으로 포커스를 옮긴다
    await waitFor(() => expect(item).toHaveFocus());
    expect(
      screen.getByText("링크 텍스트는 용도나 목적을 이해할 수 있도록 제공해야 한다."),
    ).toBeInTheDocument();
  });

  it("lists all 33 items with their status in the original order", async () => {
    mockReport();
    renderRoute(`/audits/${AUDIT_ID}?category=kwcag`);

    const tabs = await screen.findByRole("navigation", { name: "카테고리" });
    expect(
      within(tabs)
        .getAllByRole("link")
        .map((link) => link.textContent),
    ).toEqual(["접근성 감점 내역 5건", "KWCAG 검사항목 위반 3개", "성능 감점 내역 4건"]);
    expect(within(tabs).getByRole("link", { name: "KWCAG 검사항목 위반 3개" })).toHaveAttribute(
      "aria-current",
      "page",
    );

    expect(
      screen.getByText(
        (_, element) =>
          element?.tagName === "P" &&
          element.textContent ===
            "위반 3 · 확인 권장 1 · 발견 없음 6 · 해당 요소 없음 6 · 자동 검사 안 함 17",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/자동 검사는 33개 검사항목 중 16개를 일부만 확인합니다/),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/매핑 2026-12-13 판, Lighthouse 13\.7\.0, axe-core 4\.14\.1에서 확인/),
    ).toBeInTheDocument();

    const table = screen.getByRole("table", { name: /KWCAG 검사항목 33개/ });
    const items = within(table)
      .getAllByRole("row")
      .map((row) => within(row).queryAllByRole("cell"))
      .filter((cells) => cells.length === 4);
    expect(items).toHaveLength(33);
    expect(items[0]?.[0]).toHaveTextContent("5.1.1");
    expect(items[32]?.[0]).toHaveTextContent("8.2.1");
    expect(
      ["5.1.1", "6.4.2", "6.4.3", "5.3.2", "5.4.3", "5.2.1"].map((id) => {
        const cells = within(itemRow(table, id)).getAllByRole("cell");
        return [id, cells[2]?.textContent, cells[3]?.textContent];
      }),
    ).toEqual([
      ["5.1.1", "위반", "18"],
      ["6.4.2", "확인 권장", "1"],
      ["6.4.3", "위반", "18"],
      ["5.3.2", "자동 검사 안 함", ""],
      ["5.4.3", "발견 없음", ""],
      ["5.2.1", "해당 요소 없음", ""],
    ]);
    // 원칙은 행 묶음 제목이다
    expect(within(table).getByRole("rowheader", { name: "5. 인식의 용이성" })).toBeInTheDocument();
  });

  it("shows an item's requirement, scope and linked audits with their elements", async () => {
    mockReport();
    const user = userEvent.setup();
    const { router } = renderRoute(`/audits/${AUDIT_ID}?category=kwcag`);

    await user.click(await screen.findByRole("button", { name: "적절한 대체 텍스트 제공" }));
    expect(router.state.location.search).toEqual({ category: "kwcag", open: "5.1.1" });
    expect(
      screen.getByText(/버튼·링크에 대체 텍스트나 이름이 있는지 확인합니다/),
    ).toBeInTheDocument();

    const violations = screen.getByRole("list", { name: /위반으로 세는 audit/ });
    const linkName = within(violations).getByRole("button", { name: /링크의 이름 제공/ });
    expect(linkName).toHaveTextContent("실패 · 요소 18개");
    expect(
      within(violations).getByRole("button", { name: /이미지의 대체 텍스트/ }),
    ).toHaveTextContent("문제 없음");

    await user.click(linkName);
    expect(await screen.findByRole("list", { name: "위반 요소 12개" })).toBeInTheDocument();
    expect(screen.getByText(/근거: KWCAG 해설 5\.1\.1/)).toBeInTheDocument();
    // 원인 audit의 펼침은 화면 안의 상태라 URL은 검사항목까지만 가리킨다
    expect(router.state.location.search).toEqual({ category: "kwcag", open: "5.1.1" });
  });

  it("separates related audits that only ask for a review", async () => {
    mockReport();
    renderRoute(`/audits/${AUDIT_ID}?category=kwcag&open=6.4.2`);

    const related = await screen.findByRole("list", { name: /참고 audit/ });
    expect(
      within(related).getByRole("button", { name: /제목 단계를 건너뛰지 않고/ }),
    ).toHaveTextContent("실패 · 요소 1개");
    expect(screen.getByText(/실패해도 위반으로 세지 않고, 확인을 권합니다/)).toBeInTheDocument();
  });

  it("says plainly when automated checks do not reach an item", async () => {
    mockReport();
    renderRoute(`/audits/${AUDIT_ID}?category=kwcag&open=5.3.2`);

    expect(
      await screen.findByText("자동 검사로 확인하지 않습니다. 직접 점검해야 하는 검사항목입니다."),
    ).toBeInTheDocument();
    const guidance = screen.getByRole("list", { name: /Lighthouse의 직접 확인 안내/ });
    expect(within(guidance).getAllByRole("button")[0]).toHaveTextContent("직접 확인");
  });

  it("lists failed audits that no KWCAG item covers", async () => {
    mockReport();
    renderRoute(`/audits/${AUDIT_ID}?category=kwcag`);

    const section = await screen.findByRole("region", {
      name: "KWCAG 검사항목이 없는 접근성 audit 5개",
    });
    const list = within(section).getByRole("list");
    expect(
      within(list)
        .getAllByRole("button")
        .map((button) => button.textContent),
    ).toEqual([
      "화면 확대 막지 않기실패 · 요소 1개",
      "주요 콘텐츠 영역(<main>) 제공실패 · 요소 1개",
    ]);
    expect(
      within(section).getByText(/문제 없음·해당 요소 없음인 3개는 적지 않았습니다/),
    ).toBeInTheDocument();
  });

  it("warns when the measurement ran on another Lighthouse major", async () => {
    mockReport({
      ...COMPLETED_AUDIT,
      lighthouseVersion: "14.0.0",
      kwcag: { ...COMPLETED_AUDIT.kwcag!, lighthouseMajorMatches: false },
    });
    renderRoute(`/audits/${AUDIT_ID}?category=kwcag`);

    expect(
      await screen.findByText(
        /이 측정은 Lighthouse 14\.0\.0로 쟀고, 매핑은 Lighthouse 13 기준입니다/,
      ),
    ).toBeInTheDocument();
  });

  it("goes to the KWCAG tab from the score panel", async () => {
    mockReport();
    const user = userEvent.setup();
    const { router } = renderRoute(`/audits/${AUDIT_ID}`);

    const scores = await screen.findByRole("region", { name: "카테고리별 점수" });
    await user.click(
      within(scores).getByRole("link", { name: "KWCAG 위반 3개 항목 · 확인 권장 1개" }),
    );
    expect(router.state.location.search).toEqual({ category: "kwcag" });
    expect(await screen.findByRole("table", { name: /KWCAG 검사항목 33개/ })).toBeInTheDocument();
  });

  it("does not hide items that could not be judged behind zero violations", async () => {
    const kwcag = COMPLETED_AUDIT.kwcag!;
    // 위반이 없고 위반 관계 audit 하나가 오류로 끝난 측정
    const judged = {
      ...kwcag,
      principles: kwcag.principles.map((principle) => ({
        ...principle,
        guidelines: principle.guidelines.map((guideline) => ({
          ...guideline,
          items: guideline.items.map((item) => ({
            ...item,
            status:
              item.id === "5.4.3"
                ? ("ERROR" as const)
                : item.status === "VIOLATION" || item.status === "REVIEW"
                  ? ("NO_ISSUE_FOUND" as const)
                  : item.status,
          })),
        })),
      })),
    };
    mockReport({ ...COMPLETED_AUDIT, kwcag: judged });
    renderRoute(`/audits/${AUDIT_ID}`);

    const scores = await screen.findByRole("region", { name: "카테고리별 점수" });
    expect(
      within(scores).getByRole("link", { name: "KWCAG 위반 0개 항목 · 판정 못 함 1개" }),
    ).toBeInTheDocument();
  });

  it("leaves focus alone when a shared link opens an item", async () => {
    mockReport();
    renderRoute(`/audits/${AUDIT_ID}?category=kwcag&open=8.2.1`);

    const item = await screen.findByRole("button", { name: "웹 애플리케이션 접근성 준수" });
    expect(item).toHaveAttribute("aria-expanded", "true");
    expect(item).not.toHaveFocus();
  });

  it("keeps the KWCAG grid while measuring", async () => {
    mockApi(() => pendingAudit({ requestedAt: new Date().toISOString() }));
    renderRoute(`/audits/${AUDIT_ID}?category=kwcag`);

    const table = await screen.findByRole("table", { name: "KWCAG 검사항목" });
    expect(
      within(table)
        .getAllByRole("columnheader")
        .map((header) => header.textContent),
    ).toEqual(["번호", "검사항목", "상태", "발견 요소"]);
    expect(
      within(table).getByText(/끝나면 이 자리에 검사항목별 결과가 나옵니다/),
    ).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "KWCAG 검사항목" })).toHaveAttribute(
      "aria-current",
      "page",
    );
  });

  it("falls back to the first tab when a report has no KWCAG result", async () => {
    mockReport({ ...COMPLETED_AUDIT, kwcag: null });
    renderRoute(`/audits/${AUDIT_ID}?category=kwcag`);

    expect(await screen.findByRole("table", { name: /접근성 감점 내역/ })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /KWCAG 검사항목/ })).not.toBeInTheDocument();
  });
});
