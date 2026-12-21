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
    kwcag: null,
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

type AuditHistoryItem = components["schemas"]["AuditHistoryResponse"];

/** 최근 측정 네 줄: 완료, 성능 점수 없음, 실패, 측정 중 */
export const HISTORY: AuditHistoryItem[] = [
  {
    id: "01JF3K8Z5Q9X7V2M4N6P8R0T4Z",
    url: "https://www.gov.kr",
    status: "PENDING",
    requestedAt: "2026-12-12T02:40:00Z",
    accessibilityScore: null,
    performanceScore: null,
    errorCode: null,
  },
  {
    id: "01JF3K8Z5Q9X7V2M4N6P8R0T1W",
    url: "https://www.naver.com",
    status: "COMPLETED",
    requestedAt: "2026-12-10T09:58:37Z",
    accessibilityScore: 0.85,
    performanceScore: 0.56,
    errorCode: null,
  },
  {
    id: "01JF3K8Z5Q9X7V2M4N6P8R0T2X",
    url: "https://ko.wikipedia.org/wiki/%EC%9B%B9_%EC%A0%91%EA%B7%BC%EC%84%B1?useskin=vector-2022&uselang=ko",
    status: "COMPLETED",
    requestedAt: "2026-12-10T08:12:00Z",
    accessibilityScore: 0.92,
    performanceScore: null,
    errorCode: null,
  },
  {
    id: "01JF3K8Z5Q9X7V2M4N6P8R0T3Y",
    url: "https://intranet.example.kr",
    status: "FAILED",
    requestedAt: "2026-12-09T06:20:00Z",
    accessibilityScore: null,
    performanceScore: null,
    errorCode: "ERRORED_DOCUMENT_REQUEST",
  },
];

/** 로그인한 사용자 */
export const ME: Me = { name: "홍길동", provider: "github", providerName: "GitHub" };

/**
 * /api 요청을 고정 응답으로 바꾼다. handler가 undefined를 돌려주면 404 ProblemDetail.
 * DELETE는 handler가 값을 돌려주면 본문 없는 204다. 로그인했는데 최근 측정을 정하지 않으면 빈 목록이다.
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
    if (request.method() === "DELETE") {
      const deleted = handler("DELETE", pathname);
      if (deleted !== undefined) {
        await route.fulfill({ status: 204 });
        return;
      }
    }
    let body = handler(request.method(), pathname);
    if (body === undefined && options.me && pathname === "/api/v1/me/audits") {
      body = [];
    }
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
