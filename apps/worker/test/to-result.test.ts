import { describe, expect, it } from "vitest";
import { toSuccessResult } from "../src/lighthouse/to-result.js";
import { assertAuditResult, type AuditRequestV1 } from "../src/messages.js";
import { sampleLhr } from "./fixtures/lhr.js";

const request: AuditRequestV1 = {
  version: 1,
  jobId: "01JF3K8Z5Q9X7V2M4N6P8R0T1W",
  url: "https://example.com",
  categories: ["accessibility"],
  requestedAt: "2026-12-08T09:00:00Z",
};
const measuredAt = new Date("2026-12-08T09:01:12Z");

describe("toSuccessResult", () => {
  it("builds a result that satisfies the audit.result v1 schema", () => {
    const result = toSuccessResult(request, sampleLhr(), measuredAt);

    expect(() => assertAuditResult(result)).not.toThrow();
    expect(result).toMatchObject({
      version: 1,
      jobId: request.jobId,
      status: "SUCCESS",
      scores: { accessibility: 0.78 },
      measuredAt: "2026-12-08T09:01:12.000Z",
    });
  });

  it("keeps only the requested categories and their audits", () => {
    const result = toSuccessResult(request, sampleLhr(), measuredAt);
    if (result.status !== "SUCCESS") throw new Error("expected SUCCESS");
    const lhr = result.lhr as Record<string, Record<string, unknown>>;

    expect(Object.keys(lhr.categories!)).toEqual(["accessibility"]);
    expect(Object.keys(lhr.audits!).sort()).toEqual(["html-has-lang", "image-alt"]);
    expect(Object.keys(lhr.categoryGroups!).sort()).toEqual(["a11y-language", "a11y-names-labels"]);
    expect(lhr.audits!["image-alt"]).toMatchObject({
      score: 0,
      details: { items: [{ node: { selector: "body > img" } }] },
    });
    // 원본의 나머지 필드(configSettings 등)는 담지 않는다
    expect(lhr).not.toHaveProperty("configSettings");
  });

  it("keeps metric values and savings, and drops details of hidden audits", () => {
    const result = toSuccessResult(
      { ...request, categories: ["performance"] },
      sampleLhr(),
      measuredAt,
    );
    if (result.status !== "SUCCESS") throw new Error("expected SUCCESS");
    const audits = (result.lhr as { audits: Record<string, Record<string, unknown>> }).audits;

    expect(audits["first-contentful-paint"]).toMatchObject({
      numericValue: 1234.5,
      numericUnit: "millisecond",
      displayValue: "1.2 s",
    });
    // 지표와 원인 audit을 잇는 metricSavings는 값이 0인 키까지 그대로 남긴다
    expect(audits["render-blocking-insight"]).toMatchObject({
      metricSavings: { FCP: 1850, LCP: 0 },
    });
    // filmstrip(base64 이미지)처럼 리포트에 쓰지 않는 hidden 그룹의 details는 버리고 audit 정보만 남긴다
    expect(audits["screenshot-thumbnails"]).toMatchObject({ id: "screenshot-thumbnails" });
    expect(audits["screenshot-thumbnails"]).not.toHaveProperty("details");
  });

  it("keeps a null score when Lighthouse could not score the category", () => {
    const result = toSuccessResult(
      { ...request, categories: ["performance", "accessibility"] },
      sampleLhr(),
      measuredAt,
    );

    expect(() => assertAuditResult(result)).not.toThrow();
    expect(result).toMatchObject({ scores: { performance: null, accessibility: 0.78 } });
  });
});
