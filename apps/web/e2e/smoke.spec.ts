import { expect, test } from "@playwright/test";
import { AUDIT_ID, expectNoA11yViolations, mockApi, pendingAudit } from "./fixtures";

test("home page has no accessibility violations", async ({ page }) => {
  await mockApi(page, () => undefined);
  await page.goto("/");

  await expect(page.getByRole("heading", { level: 1, name: "측정할 주소" })).toBeVisible();
  await expect(page).toHaveTitle("LightTrace");
  await expectNoA11yViolations(page);
});

test("audit page loads the audit through the api", async ({ page }) => {
  await mockApi(page, (method, path) =>
    method === "GET" && path === `/api/v1/audits/${AUDIT_ID}` ? pendingAudit() : undefined,
  );

  await page.goto(`/audits/${AUDIT_ID}`);

  await expect(
    page.getByRole("heading", { level: 1, name: "https://example.com/ 측정 리포트" }),
  ).toBeVisible();
});

test("missing audit shows the api message", async ({ page }) => {
  await mockApi(page, () => undefined);

  await page.goto(`/audits/${AUDIT_ID}`);

  await expect(
    page.getByRole("heading", { level: 1, name: "측정을 찾을 수 없습니다" }),
  ).toBeVisible();
  await expect(page.getByText(`측정을 찾을 수 없습니다: ${AUDIT_ID}`)).toBeVisible();
  await expectNoA11yViolations(page);
});
