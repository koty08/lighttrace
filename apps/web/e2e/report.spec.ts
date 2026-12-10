import { expect, test } from "@playwright/test";
import type { Page } from "@playwright/test";
import {
  AUDIT_ID,
  COMPLETED_AUDIT,
  expectNoA11yViolations,
  failedAudit,
  LINK_NAME_DETAIL,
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
    name: "링크에 인식 가능한 이름이 포함되어 있지 않습니다",
  });
  await expect(third).toBeFocused();
  await expect(third).toHaveAttribute("aria-expanded", "true");
  await expect(page).toHaveURL(/open=link-name/);
});

test("pending and failed reports pass axe", async ({ page }) => {
  let audit = pendingAudit();
  await mockApi(page, () => audit);

  await page.goto(`/audits/${AUDIT_ID}`);
  await expect(page.getByText("측정 중", { exact: true })).toBeVisible();
  await expectNoA11yViolations(page);

  audit = failedAudit();
  await page.reload();
  await expect(page.getByRole("button", { name: "다시 측정" })).toBeVisible();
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
    expect(scoresBox!.height).toBeLessThan(200);
    await expectNoA11yViolations(page);
  });
});

/** 장부 머리글 칸들의 [왼쪽, 오른쪽] 위치. 숨은 열은 빠진다 */
async function columnEdges(page: Page, name: RegExp) {
  return page
    .getByRole("table", { name })
    .getByRole("columnheader")
    .evaluateAll((headers) =>
      headers
        .map((header) => header.getBoundingClientRect())
        .filter((box) => box.width > 0)
        .map((box) => [Math.round(box.left), Math.round(box.right)]),
    );
}

for (const width of [390, 700, 1440]) {
  test(`expanding a row keeps the ledger columns in place at ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 });
    await mockReport(page);
    await page.goto(`/audits/${AUDIT_ID}`);
    const before = await columnEdges(page, /접근성 감점 내역/);

    await page
      .getByRole("button", { name: "링크에 인식 가능한 이름이 포함되어 있지 않습니다" })
      .click();
    await expect(page.getByRole("list", { name: "위반 요소 12개" })).toBeVisible();

    expect(await columnEdges(page, /접근성 감점 내역/)).toEqual(before);
  });
}
