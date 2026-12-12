import { expect, test } from "@playwright/test";
import { expectNoA11yViolations, ME, mockApi } from "./fixtures";

const PROVIDERS = [
  { id: "github", name: "GitHub" },
  { id: "google", name: "Google" },
];

test("a visitor is sent to log in when measuring, keeping the address", async ({ page }) => {
  await mockApi(page, (_method, path) =>
    path === "/api/v1/auth/providers" ? PROVIDERS : undefined,
  );
  await page.goto("/");

  await expect(page.getByText(/측정하려면 로그인이 필요합니다/)).toBeVisible();
  await page.getByRole("textbox", { name: "측정할 주소" }).fill("example.com");
  await page.getByRole("button", { name: "측정하기" }).click();

  await expect(page.getByRole("heading", { level: 1, name: "로그인" })).toBeVisible();
  await expect(page.getByRole("link", { name: "GitHub으로 계속하기" })).toHaveAttribute(
    "href",
    `/api/v1/auth/login/github?redirect=${encodeURIComponent(`/?url=${encodeURIComponent("https://example.com")}`)}`,
  );
});

for (const width of [390, 1440]) {
  test(`the login page passes axe at ${width}px, with an error`, async ({ page }) => {
    await page.setViewportSize({ width, height: 900 });
    await mockApi(page, (_method, path) =>
      path === "/api/v1/auth/providers" ? PROVIDERS : undefined,
    );
    await page.goto("/login?error=oauth");

    await expect(page.getByRole("alert")).toHaveText("로그인하지 못했습니다. 다시 시도해 주세요.");
    await expect(page.getByRole("link", { name: "Google로 계속하기" })).toBeVisible();
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    );
    expect(overflow).toBe(0);
    await expectNoA11yViolations(page);
  });
}

test("the account page and its delete confirmation pass axe", async ({ page }) => {
  await mockApi(page, () => undefined, { me: ME });
  await page.goto("/account");

  await expect(page.getByRole("heading", { level: 1, name: "계정" })).toBeVisible();
  await expect(page.getByRole("link", { name: "홍길동 계정" })).toBeVisible();
  await expectNoA11yViolations(page);

  const trigger = page.getByRole("button", { name: "계정 삭제" });
  await trigger.click();
  const dialog = page.getByRole("dialog", { name: "계정을 삭제할까요?" });
  await expect(dialog.getByRole("button", { name: "취소" })).toBeFocused();
  await expectNoA11yViolations(page);

  // Esc로 닫으면 포커스가 삭제 버튼으로 돌아간다
  await page.keyboard.press("Escape");
  await expect(dialog).toBeHidden();
  await expect(trigger).toBeFocused();
});
