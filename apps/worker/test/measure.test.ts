import type { Result } from "lighthouse";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MAX_FAILURES, measure, requiredRuns } from "../src/audit/measure.js";
import { AuditFailedError } from "../src/lighthouse/run-audit.js";
import { toFailedResult } from "../src/lighthouse/to-result.js";
import { assertAuditResult, type AuditRequestV1 } from "../src/messages.js";
import { sampleLhr } from "./fixtures/lhr.js";

const request: AuditRequestV1 = {
  version: 1,
  jobId: "01JF3K8Z5Q9X7V2M4N6P8R0T1W",
  url: "https://example.com",
  categories: ["accessibility"],
  requestedAt: "2026-12-08T09:00:00Z",
};
const now = () => new Date("2026-12-08T09:01:12Z");

/** 주어진 순서대로 실패(Error)하거나 LHR을 돌려주는 runAudit */
function runAuditSequence(...outcomes: (Result | Error)[]) {
  const fn = vi.fn((): Promise<Result> => {
    const next = outcomes.shift();
    if (next === undefined) throw new Error("runAudit called more times than expected");
    return next instanceof Error ? Promise.reject(next) : Promise.resolve(next);
  });
  return fn;
}

/** 모든 주소를 허용하는 URL 검사 */
const checkUrl = vi.fn(() => Promise.resolve());

beforeEach(() => {
  checkUrl.mockClear();
  vi.spyOn(console, "warn").mockImplementation(() => {});
});

describe("measure", () => {
  it("returns SUCCESS on the first successful run", async () => {
    const runAudit = runAuditSequence(sampleLhr());

    const result = await measure(request, { runAudit, checkUrl, performanceRuns: 3, now });

    expect(result).toMatchObject({ status: "SUCCESS", scores: { accessibility: 0.78 } });
    expect(runAudit).toHaveBeenCalledTimes(1);
    expect(runAudit).toHaveBeenCalledWith(request.url, request.categories);
  });

  it("retries after transient failures and returns SUCCESS", async () => {
    const runAudit = runAuditSequence(
      new AuditFailedError("TIMEOUT", "too slow"),
      new Error("Chrome failed to launch"),
      sampleLhr(),
    );

    const result = await measure(request, { runAudit, checkUrl, performanceRuns: 3, now });

    expect(result.status).toBe("SUCCESS");
    expect(runAudit).toHaveBeenCalledTimes(3);
  });

  it(`returns FAILED with the last error after ${MAX_FAILURES} failures`, async () => {
    const runAudit = runAuditSequence(
      new AuditFailedError("TIMEOUT", "too slow"),
      new AuditFailedError("PAGE_HUNG", "hung"),
      new AuditFailedError("ERRORED_DOCUMENT_REQUEST", "status code 500"),
    );

    const result = await measure(request, { runAudit, checkUrl, performanceRuns: 3, now });

    expect(result).toEqual(
      toFailedResult(request, "ERRORED_DOCUMENT_REQUEST", "status code 500", now()),
    );
    expect(() => assertAuditResult(result)).not.toThrow();
    expect(runAudit).toHaveBeenCalledTimes(MAX_FAILURES);
  });

  it("does not retry a non-retryable failure", async () => {
    const runAudit = runAuditSequence(new AuditFailedError("BLOCKED_URL", "blocked", false));

    const result = await measure(request, { runAudit, checkUrl, performanceRuns: 3, now });

    expect(result).toMatchObject({ status: "FAILED", error: { code: "BLOCKED_URL" } });
    expect(runAudit).toHaveBeenCalledTimes(1);
  });

  it("reports unexpected errors and invalid codes as UNEXPECTED_ERROR", async () => {
    const unexpected = await measure(request, {
      checkUrl,
      runAudit: runAuditSequence(new Error("a"), new Error("b"), new Error("Chrome died")),
      performanceRuns: 3,
      now,
    });
    const invalidCode = await measure(request, {
      checkUrl,
      runAudit: runAuditSequence(new AuditFailedError("lowercase-code", "bad code", false)),
      performanceRuns: 3,
      now,
    });

    expect(unexpected).toMatchObject({
      error: { code: "UNEXPECTED_ERROR", message: "Chrome died" },
    });
    expect(invalidCode).toMatchObject({ error: { code: "UNEXPECTED_ERROR", message: "bad code" } });
  });

  it("fills an empty error message with the code", async () => {
    const result = await measure(request, {
      checkUrl,
      runAudit: runAuditSequence(new AuditFailedError("BLOCKED_URL", "", false)),
      performanceRuns: 3,
      now,
    });

    // error.message는 스키마상 minLength 1이다
    expect(result).toMatchObject({ error: { code: "BLOCKED_URL", message: "BLOCKED_URL" } });
    expect(() => assertAuditResult(result)).not.toThrow();
  });
});

/** 성능 점수만 다른 LHR */
function lhrWithPerformance(score: number | null, fetchTime = "2026-12-08T09:01:10.000Z"): Result {
  const lhr = sampleLhr();
  lhr.categories.performance!.score = score;
  lhr.fetchTime = fetchTime;
  return lhr;
}

describe("measure with performance", () => {
  const performanceRequest: AuditRequestV1 = {
    ...request,
    categories: ["performance", "accessibility"],
  };

  it("runs once when performance is not requested", () => {
    expect(requiredRuns(["accessibility"], 3)).toBe(1);
    expect(requiredRuns(["performance", "accessibility"], 3)).toBe(3);
  });

  it("stores the scores and LHR of the median performance run", async () => {
    const runAudit = runAuditSequence(
      lhrWithPerformance(0.9, "run-1"),
      lhrWithPerformance(0.5, "run-2"),
      lhrWithPerformance(0.7, "run-3"),
    );

    const result = await measure(performanceRequest, {
      runAudit,
      checkUrl,
      performanceRuns: 3,
      now,
    });

    expect(runAudit).toHaveBeenCalledTimes(3);
    expect(result).toMatchObject({
      status: "SUCCESS",
      scores: { performance: 0.7, accessibility: 0.78 },
      lhr: { fetchTime: "run-3" },
    });
  });

  it("keeps collecting runs while failures stay within the budget", async () => {
    const runAudit = runAuditSequence(
      lhrWithPerformance(0.6),
      new AuditFailedError("TIMEOUT", "too slow"),
      lhrWithPerformance(0.8),
      new AuditFailedError("PAGE_HUNG", "hung"),
      lhrWithPerformance(0.7),
    );

    const result = await measure(performanceRequest, {
      runAudit,
      checkUrl,
      performanceRuns: 3,
      now,
    });

    expect(runAudit).toHaveBeenCalledTimes(5);
    expect(result).toMatchObject({ status: "SUCCESS", scores: { performance: 0.7 } });
  });

  it(`fails when failures reach ${MAX_FAILURES} even after some successful runs`, async () => {
    const runAudit = runAuditSequence(
      lhrWithPerformance(0.6),
      new AuditFailedError("TIMEOUT", "1"),
      lhrWithPerformance(0.8),
      new AuditFailedError("TIMEOUT", "2"),
      new AuditFailedError("PAGE_HUNG", "3"),
    );

    const result = await measure(performanceRequest, {
      runAudit,
      checkUrl,
      performanceRuns: 3,
      now,
    });

    expect(result).toMatchObject({ status: "FAILED", error: { code: "PAGE_HUNG" } });
  });
});

describe("measure with URL checks", () => {
  const blockedUrl = new AuditFailedError("BLOCKED_URL", "blocked", false);

  it("checks the requested URL and the final URL of each run", async () => {
    const lhr = { ...sampleLhr(), mainDocumentUrl: "https://www.example.com/" };

    const result = await measure(request, {
      runAudit: runAuditSequence(lhr),
      checkUrl,
      performanceRuns: 3,
      now,
    });

    expect(result.status).toBe("SUCCESS");
    expect(checkUrl.mock.calls).toEqual([[request.url], ["https://www.example.com/"]]);
  });

  it("does not run Lighthouse when the requested URL is blocked", async () => {
    const runAudit = runAuditSequence();

    const result = await measure(request, {
      runAudit,
      checkUrl: () => Promise.reject(blockedUrl),
      performanceRuns: 3,
      now,
    });

    expect(result).toMatchObject({ status: "FAILED", error: { code: "BLOCKED_URL" } });
    expect(runAudit).not.toHaveBeenCalled();
  });

  it("discards the result when a redirect ends on a blocked address", async () => {
    const lhr = { ...sampleLhr(), mainDocumentUrl: "http://169.254.169.254/" };
    const runAudit = runAuditSequence(lhr);

    const result = await measure(request, {
      runAudit,
      checkUrl: (url) => (url === request.url ? Promise.resolve() : Promise.reject(blockedUrl)),
      performanceRuns: 3,
      now,
    });

    expect(result).toEqual(toFailedResult(request, "BLOCKED_URL", "blocked", now()));
    expect(runAudit).toHaveBeenCalledTimes(1);
  });
});

describe("toFailedResult", () => {
  it("builds a FAILED result that satisfies the audit.result v1 schema", () => {
    const result = toFailedResult(request, "TIMEOUT", "측정이 끝나지 않았습니다", now());

    expect(() => assertAuditResult(result)).not.toThrow();
    expect(result).toEqual({
      version: 1,
      jobId: request.jobId,
      status: "FAILED",
      error: { code: "TIMEOUT", message: "측정이 끝나지 않았습니다" },
      measuredAt: "2026-12-08T09:01:12.000Z",
    });
  });
});
