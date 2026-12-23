import { expect, test } from "@playwright/test";
import type { Page } from "@playwright/test";
import {
  AUDIT_ID,
  COMPLETED_AUDIT,
  expectNoA11yViolations,
  failedAudit,
  LCP_BREAKDOWN_DETAIL,
  LCP_DETAIL,
  LINK_NAME_DETAIL,
  ME,
  mockApi,
  pendingAudit,
  RENDER_BLOCKING_DETAIL,
} from "./fixtures";

async function mockReport(page: Page) {
  await mockApi(page, (_method, path) => {
    if (path === `/api/v1/audits/${AUDIT_ID}`) {
      return COMPLETED_AUDIT;
    }
    if (path.endsWith("/lighthouse-audits/link-name")) {
      return LINK_NAME_DETAIL;
    }
    if (path.endsWith("/lighthouse-audits/render-blocking-insight")) {
      return RENDER_BLOCKING_DETAIL;
    }
    if (path.endsWith("/lighthouse-audits/largest-contentful-paint")) {
      return LCP_DETAIL;
    }
    if (path.endsWith("/lighthouse-audits/lcp-breakdown-insight")) {
      return LCP_BREAKDOWN_DETAIL;
    }
    return undefined;
  });
}

test("completed report reads as a ledger and passes axe", async ({ page }) => {
  await mockReport(page);
  await page.goto(`/audits/${AUDIT_ID}`);

  const ledger = page.getByRole("table", { name: /접근성 감점 내역/ });
  await expect(ledger.getByRole("row").last()).toContainText("85.0");
  await expect(page).toHaveTitle("www.naver.com 측정 리포트 · LightTrace");
  await expectNoA11yViolations(page);
});

test("expanded rows and the performance tab pass axe", async ({ page }) => {
  await mockReport(page);
  await page.goto(`/audits/${AUDIT_ID}?open=link-name`);

  await expect(page.getByRole("list", { name: "위반 요소 12개" })).toBeVisible();
  await expectNoA11yViolations(page);

  await page.getByRole("link", { name: "성능 감점 내역 4건" }).click();
  await page.getByRole("button", { name: "렌더링 차단 요청" }).click();
  await expect(page.getByRole("columnheader", { name: "전송 크기" })).toBeVisible();
  await expect(page).toHaveURL(/category=performance/);
  await expect(page).toHaveURL(/open=render-blocking-insight/);
  await expectNoA11yViolations(page);
});

test("a metric row lists its causes and opens one inside the row, passing axe", async ({
  page,
}) => {
  await mockReport(page);
  await page.goto(`/audits/${AUDIT_ID}?category=performance&open=largest-contentful-paint`);

  const causes = page.getByRole("list", { name: "LCP에 영향을 준 항목 5개" });
  await expect(causes).toBeVisible();
  await causes.getByRole("button", { name: /^LCP 분석/ }).click();
  await expect(page.getByRole("heading", { level: 4, name: "LCP 요소 1개" })).toBeVisible();
  await expect(page.getByRole("columnheader", { name: "하위 파트" })).toBeVisible();
  await expectNoA11yViolations(page);
});

test("J and K move through the ledger from the keyboard", async ({ page }) => {
  await mockReport(page);
  await page.goto(`/audits/${AUDIT_ID}`);
  const ledger = page.getByRole("table", { name: /접근성 감점 내역/ });
  await expect(ledger).toBeVisible();

  // 단축키는 장부 안에 포커스가 있을 때만 동작한다
  await page.keyboard.press("j");
  await expect(page).not.toHaveURL(/open=/);
  await ledger.getByRole("button").first().focus();

  await page.keyboard.press("j");
  await page.keyboard.press("j");
  await page.keyboard.press("j");

  const third = page.getByRole("button", {
    name: "링크의 이름 제공",
  });
  await expect(third).toBeFocused();
  await expect(third).toHaveAttribute("aria-expanded", "true");
  await expect(page).toHaveURL(/open=link-name/);
});

test("the KWCAG tab opens from a ledger number and passes axe", async ({ page }) => {
  await mockReport(page);
  await page.goto(`/audits/${AUDIT_ID}`);

  const row = page
    .getByRole("row")
    .filter({ has: page.getByRole("button", { name: "링크의 이름 제공" }) });
  await row.getByRole("link", { name: /^6\.4\.3/ }).click();

  await expect(page).toHaveURL(/category=kwcag&open=6\.4\.3/);
  const item = page.getByRole("button", { name: "적절한 링크 텍스트" });
  await expect(item).toBeFocused();
  await expect(item).toBeInViewport();
  await expectNoA11yViolations(page);

  await page
    .getByRole("list", { name: /위반으로 세는 audit/ })
    .getByRole("button")
    .click();
  await expect(page.getByRole("list", { name: "위반 요소 12개" })).toBeVisible();
  await expectNoA11yViolations(page);
});

test("pending and failed reports pass axe", async ({ page }) => {
  let audit = pendingAudit();
  await mockApi(page, () => audit, { me: ME });

  await page.goto(`/audits/${AUDIT_ID}`);
  await expect(page.getByText("측정 중", { exact: true })).toBeVisible();
  await expectNoA11yViolations(page);

  audit = failedAudit();
  await page.reload();
  await expect(page.getByRole("button", { name: "다시 측정" })).toBeVisible();
  await expectNoA11yViolations(page);

  await page.getByRole("link", { name: "KWCAG 검사항목" }).click();
  await expect(page.getByRole("table", { name: "KWCAG 검사항목" })).toBeVisible();
  await expectNoA11yViolations(page);
});

test.describe("narrow screen", () => {
  test.use({ viewport: { width: 390, height: 844 } });

  test("score panel becomes a band above the ledger and passes axe", async ({ page }) => {
    await mockReport(page);
    await page.goto(`/audits/${AUDIT_ID}`);

    const scores = page.getByRole("region", { name: "카테고리별 점수" });
    const ledger = page.getByRole("table", { name: /접근성 감점 내역/ });
    await expect(ledger).toBeVisible();
    const scoresBox = await scores.boundingBox();
    const ledgerBox = await ledger.boundingBox();
    expect(scoresBox!.y + scoresBox!.height).toBeLessThanOrEqual(ledgerBox!.y);
    expect(scoresBox!.height).toBeLessThan(240);
    await expectNoA11yViolations(page);
  });

  test("the KWCAG tab fits and passes axe", async ({ page }) => {
    await mockReport(page);
    await page.goto(`/audits/${AUDIT_ID}?category=kwcag&open=5.1.1`);

    await expect(page.getByRole("button", { name: "적절한 대체 텍스트 제공" })).toBeVisible();
    // 세 탭이 가로로 넘치지 않고 한 줄에 다 들어온다
    const edges = await page
      .getByRole("navigation", { name: "카테고리" })
      .getByRole("link")
      .evaluateAll((tabs) => tabs.map((tab) => tab.getBoundingClientRect().right));
    expect(edges).toHaveLength(3);
    expect(Math.max(...edges)).toBeLessThanOrEqual(390 - 16);
    await expectNoA11yViolations(page);
  });
});

for (const width of [390, 1440]) {
  test(`each ledger row has its KWCAG links once, visible, at ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 });
    await mockReport(page);
    await page.goto(`/audits/${AUDIT_ID}`);

    // 넓은 화면은 KWCAG 칸, 좁은 화면은 적요 아래 줄에만 링크가 있다. 숨은 쪽 링크에는 포커스가 가지 않는다
    const row = page
      .getByRole("row")
      .filter({ has: page.getByRole("button", { name: "링크의 이름 제공" }) });
    const links = row.getByRole("link");
    await expect(links).toHaveCount(2);
    for (const link of await links.all()) {
      await expect(link).toBeVisible();
    }
  });
}

/** 장부 머리글 칸들의 [왼쪽, 오른쪽] 위치. 숨은 열과, 펼친 상세 안에 든 표의 머리글은 빠진다 */
async function columnEdges(page: Page, name: RegExp) {
  return page
    .getByRole("table", { name })
    .locator(":scope > thead > tr > th")
    .evaluateAll((headers) =>
      headers
        .map((header) => header.getBoundingClientRect())
        .filter((box) => box.width > 0)
        .map((box) => [Math.round(box.left), Math.round(box.right)]),
    );
}

for (const width of [390, 700, 1440]) {
  test(`expanding a KWCAG item keeps its columns in place at ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 });
    await mockReport(page);
    await page.goto(`/audits/${AUDIT_ID}?category=kwcag`);
    const before = await columnEdges(page, /KWCAG 검사항목 33개/);

    await page.getByRole("button", { name: "적절한 링크 텍스트" }).click();
    await page
      .getByRole("list", { name: /위반으로 세는 audit/ })
      .getByRole("button")
      .click();
    await expect(page.getByRole("list", { name: "위반 요소 12개" })).toBeVisible();

    expect(await columnEdges(page, /KWCAG 검사항목 33개/)).toEqual(before);
  });

  test(`expanding a row keeps the ledger columns in place at ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 });
    await mockReport(page);
    await page.goto(`/audits/${AUDIT_ID}`);
    const before = await columnEdges(page, /접근성 감점 내역/);

    await page.getByRole("button", { name: "링크의 이름 제공" }).click();
    await expect(page.getByRole("list", { name: "위반 요소 12개" })).toBeVisible();

    expect(await columnEdges(page, /접근성 감점 내역/)).toEqual(before);
  });

  test(`opening a metric cause keeps the ledger columns in place at ${width}px`, async ({
    page,
  }) => {
    await page.setViewportSize({ width, height: 900 });
    await mockReport(page);
    await page.goto(`/audits/${AUDIT_ID}?category=performance`);
    const before = await columnEdges(page, /성능 감점 내역/);

    await page.getByRole("button", { name: /^Largest Contentful Paint/ }).click();
    const causes = page.getByRole("list", { name: "LCP에 영향을 준 항목 5개" });
    await causes.getByRole("button", { name: /^LCP 분석/ }).click();
    await expect(page.getByRole("columnheader", { name: "하위 파트" })).toBeVisible();

    expect(await columnEdges(page, /성능 감점 내역/)).toEqual(before);
    // 원인 목록이 화면 밖으로 넘치지 않는다
    const box = await causes.boundingBox();
    expect(box!.x + box!.width).toBeLessThanOrEqual(width);
  });
}
