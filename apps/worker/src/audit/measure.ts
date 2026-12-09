// 작업 하나를 측정해 발행할 결과를 만든다. 성능 점수는 실행마다 흔들리므로 performance를 요청하면 여러 번 재서
// 가운데 실행을 고르고(docs/architecture.md 5절), 접근성만이면 한 번 잰다.
// 실행이 실패하면 같은 작업 안에서 다시 실행하고, 실패가 쌓이면 마지막 원인을 담은 FAILED 결과를 만든다.
// 결과는 항상 돌려주고 던지지 않는다. 재시도를 브로커(requeue)가 아니라 여기서 하는 이유는 4.9 참고.
import type { Result } from "lighthouse";
import { pickMedianRun } from "../lighthouse/median-run.js";
import { AuditFailedError } from "../lighthouse/run-audit.js";
import { toFailedResult, toSuccessResult } from "../lighthouse/to-result.js";
import type { AuditRequestV1, AuditResultV1, Category } from "../messages.js";

/** 작업 하나에서 허용하는 실패 횟수(여러 번 재는 실행 전체 합계). 이만큼 실패하면 FAILED로 끝낸다 */
export const MAX_FAILURES = 3;

const ERROR_CODE_PATTERN = /^[A-Z][A-Z0-9_]*$/;

export interface MeasureDeps {
  /** Lighthouse 1회 실행. 실패하면 던진다 ({@link AuditFailedError}) */
  runAudit: (url: string, categories: readonly Category[]) => Promise<Result>;
  /** 열어도 되는 주소인지 검사한다. 아니면 던진다 (src/url/url-guard.ts) */
  checkUrl: (url: string) => Promise<void>;
  /** performance를 요청했을 때 성공시킬 실행 횟수. 접근성 등만 요청하면 1회다 */
  performanceRuns: number;
  now?: () => Date;
}

interface Failure {
  code: string;
  message: string;
  retryable: boolean;
}

function toFailure(e: unknown): Failure {
  if (e instanceof AuditFailedError) {
    // Lighthouse가 준 코드가 스키마 패턴에 맞지 않으면 발행할 수 없으므로 일반 코드로 바꾼다
    const code = ERROR_CODE_PATTERN.test(e.code) ? e.code : "UNEXPECTED_ERROR";
    return { code, message: e.message || code, retryable: e.retryable };
  }
  // Chrome 실행 실패 등 예상하지 못한 오류. 일시적일 수 있어 재시도한다
  const message = e instanceof Error && e.message ? e.message : String(e) || "UNEXPECTED_ERROR";
  return { code: "UNEXPECTED_ERROR", message, retryable: true };
}

/** 요청 카테고리에 따라 성공시킬 실행 횟수. 접근성 점수는 실행마다 거의 같아 반복하지 않는다 */
export function requiredRuns(categories: readonly Category[], performanceRuns: number): number {
  return categories.includes("performance") ? performanceRuns : 1;
}

export async function measure(request: AuditRequestV1, deps: MeasureDeps): Promise<AuditResultV1> {
  const now = deps.now ?? (() => new Date());
  const required = requiredRuns(request.categories, deps.performanceRuns);
  const runs: Result[] = [];
  let failures = 0;
  while (runs.length < required) {
    try {
      // 실행마다 다시 검사한다. DNS 응답이 바뀌었을 수 있다
      await deps.checkUrl(request.url);
      const lhr = await deps.runAudit(request.url, request.categories);
      // 리다이렉트로 내부망에 닿았으면 결과(페이지 내용이 담긴 LHR)를 버린다
      await deps.checkUrl(lhr.mainDocumentUrl ?? lhr.finalDisplayedUrl);
      runs.push(lhr);
      console.log(
        `[worker] 실행 성공 jobId=${request.jobId} (${runs.length}/${required}) ${scoreSummary(lhr)}`,
      );
    } catch (e) {
      const failure = toFailure(e);
      failures++;
      console.warn(
        `[worker] 측정 실패 jobId=${request.jobId} (${failures}/${MAX_FAILURES}) ${failure.code}: ${failure.message}`,
      );
      if (!failure.retryable || failures >= MAX_FAILURES) {
        return toFailedResult(request, failure.code, failure.message, now());
      }
    }
  }
  return toSuccessResult(request, pickMedianRun(runs), now());
}

function scoreSummary(lhr: Result): string {
  return Object.values(lhr.categories)
    .map((category) => `${category.id}=${category.score ?? "null"}`)
    .join(" ");
}
