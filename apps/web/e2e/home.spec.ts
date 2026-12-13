import { expect, test } from "@playwright/test";
import { expectNoA11yViolations, HISTORY, ME, mockApi, pendingAudit } from "./fixtures";

const NEW_ID = "01JF3K9Q0000000000000000NEW";

test("requesting an audit opens its report, and the error state passes axe", async ({ page }) => {
  await mockApi(
    page,
    (method, path) => {
      if (method === "POST" && path === "/api/v1/audits") {
        return pendingAudit({ id: NEW_ID });
      }
      if (method === "GET" && path === `/api/v1/audits/${NEW_ID}`) {
        return pendingAudit({ id: NEW_ID });
      }
      return undefined;
    },
    { me: ME },
  );
  await page.goto("/");

  const field = page.getByRole("textbox", { name: "측정할 주소" });
  await expect(page.getByRole("textbox")).toHaveCount(1);
  await field.fill("ftp://example.com");
  await page.getByRole("button", { name: "측정하기" }).click();
  await expect(page.getByRole("alert")).toHaveText(
    "http 또는 https로 시작하는 웹 주소를 입력하세요",
  );
  await expectNoA11yViolations(page);

  // Chromium은 호스트의 공백을 %20으로 바꿔 받아들이므로, 폼이 먼저 막는지 실제 브라우저에서 본다
  await field.fill("exa mple.com");
  await page.getByRole("button", { name: "측정하기" }).click();
  await expect(page.getByRole("alert")).toHaveText(
    "주소에 공백이 들어 있습니다. 공백을 지우고 다시 입력하세요",
  );
  await expect(page).toHaveURL(/\/$/);

  await field.fill("example.com");
  await page.getByRole("button", { name: "측정하기" }).click();
  await expect(page).toHaveURL(new RegExp(`/audits/${NEW_ID}$`));
});

for (const width of [390, 700, 1440]) {
  test(`the example ledger fits the page and passes axe at ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 });
    await mockApi(page, () => undefined);
    await page.goto("/");

    const ledger = page.getByRole("table", { name: /예시 리포트의 접근성 감점 내역/ });
    await expect(ledger.getByRole("row").last()).toContainText("85.0");
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    );
    expect(overflow).toBe(0);
    // 입력이 예시보다 먼저 온다 (좁은 화면에서는 위, 넓은 화면에서는 왼쪽)
    const field = await page.getByRole("textbox", { name: "측정할 주소" }).boundingBox();
    const table = await ledger.boundingBox();
    expect(width >= 1024 ? field!.x < table!.x : field!.y < table!.y).toBe(true);
    await expectNoA11yViolations(page);
  });
}

for (const width of [390, 700, 1440]) {
  test(`my recent audits fit the page and pass axe at ${width}px`, async ({ page }) => {
    let audits = HISTORY;
    await page.setViewportSize({ width, height: 900 });
    await mockApi(
      page,
      (method, path) => {
        if (method === "DELETE") {
          audits = audits.filter((audit) => !path.endsWith(audit.id));
          return {};
        }
        return path === "/api/v1/me/audits" ? audits : undefined;
      },
      { me: ME },
    );
    await page.goto("/");

    const table = page.getByRole("table", { name: /^최근 측정/ });
    await expect(table.getByRole("row")).toHaveCount(5);
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    );
    expect(overflow).toBe(0);
    await expectNoA11yViolations(page);

    // 예시 장부는 접혀 있다가 제목을 누르면 열린다
    const example = page.getByRole("table", { name: /예시 리포트/ });
    await expect(example).toHaveCount(0);
    await page.getByRole("button", { name: "리포트는 통장처럼 읽습니다" }).click();
    await expect(example).toBeVisible();
    await expectNoA11yViolations(page);

    // 지운 줄의 다음 줄로 포커스가 간다
    await page.getByRole("button", { name: /^www\.naver\.com .* 지우기$/ }).press("Enter");
    await expect(table.getByRole("row")).toHaveCount(4);
    await expect(table.getByRole("link", { name: /^ko\.wikipedia\.org/ })).toBeFocused();
  });
}
