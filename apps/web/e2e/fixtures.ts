import AxeBuilder from "@axe-core/playwright";
import { expect } from "@playwright/test";
import type { Page } from "@playwright/test";
import type { components } from "../src/shared/api/schema";

type Audit = components["schemas"]["AuditResponse"];

export const AUDIT_ID = "01JF3K8Z5Q9X7V2M4N6P8R0T1W";

export function pendingAudit(overrides: Partial<Audit> = {}): Audit {
  return {
    id: AUDIT_ID,
    url: "https://example.com/",
    status: "PENDING",
    requestedAt: "2026-12-10T05:32:00Z",
    measuredAt: null,
    scores: null,
    lighthouseVersion: null,
    categories: [],
    error: null,
    ...overrides,
  };
}

/** /api 요청을 고정 응답으로 바꾼다. handler가 undefined를 돌려주면 404 ProblemDetail */
export async function mockApi(page: Page, handler: (method: string, path: string) => unknown) {
  await page.route("**/api/**", async (route) => {
    const request = route.request();
    const { pathname } = new URL(request.url());
    const body = handler(request.method(), pathname);
    if (body === undefined) {
      await route.fulfill({
        status: 404,
        contentType: "application/problem+json",
        json: { status: 404, detail: `측정을 찾을 수 없습니다: ${pathname.split("/").pop()}` },
      });
      return;
    }
    await route.fulfill({ json: body });
  });
}

/** axe로 WCAG 2.2 AA와 모범 사례 위반이 없는지 확인한다 */
export async function expectNoA11yViolations(page: Page) {
  const results = await new AxeBuilder({ page })
    .withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa", "wcag22aa", "best-practice"])
    .analyze();
  const violations = results.violations.map((violation) => ({
    rule: violation.id,
    impact: violation.impact,
    targets: violation.nodes.map((node) => node.target.join(" ")),
  }));
  expect(violations).toEqual([]);
}
