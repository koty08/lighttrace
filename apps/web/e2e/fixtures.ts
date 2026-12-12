import AxeBuilder from "@axe-core/playwright";
import { expect } from "@playwright/test";
import type { Page } from "@playwright/test";
import type { components } from "../src/shared/api/schema";

import { COMPLETED_AUDIT } from "../src/test/data/reports";

export {
  COMPLETED_AUDIT,
  LCP_BREAKDOWN_DETAIL,
  LCP_DETAIL,
  LINK_NAME_DETAIL,
  RENDER_BLOCKING_DETAIL,
} from "../src/test/data/reports";

type Audit = components["schemas"]["AuditResponse"];

export const AUDIT_ID = COMPLETED_AUDIT.id;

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

export function failedAudit(): Audit {
  return pendingAudit({
    status: "FAILED",
    measuredAt: "2026-12-10T05:33:10Z",
    error: {
      code: "ERRORED_DOCUMENT_REQUEST",
      message:
        "Lighthouse에서 사용자가 요청한 페이지를 안정적으로 로드할 수 없습니다. (상태 코드: 500)",
    },
  });
}

type Me = components["schemas"]["MeResponse"];

/** 로그인한 사용자 */
export const ME: Me = { name: "홍길동", provider: "github", providerName: "GitHub" };

/**
 * /api 요청을 고정 응답으로 바꾼다. handler가 undefined를 돌려주면 404 ProblemDetail.
 * 내 정보(GET /api/v1/me)는 handler에 묻지 않고 options.me로 정한다(없으면 401, 로그인하지 않음)
 */
export async function mockApi(
  page: Page,
  handler: (method: string, path: string) => unknown,
  options: { me?: Me } = {},
) {
  await page.route("**/api/**", async (route) => {
    const request = route.request();
    const { pathname } = new URL(request.url());
    if (request.method() === "GET" && pathname === "/api/v1/me") {
      await (options.me
        ? route.fulfill({ json: options.me })
        : route.fulfill({
            status: 401,
            contentType: "application/problem+json",
            json: { status: 401, detail: "로그인이 필요합니다" },
          }));
      return;
    }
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
