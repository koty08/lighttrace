// Lighthouse Result(LHR)를 audit.result 메시지로 바꾼다.
// LHR 원본은 성능 trace 등으로 커서, 요청한 카테고리에 속한 audit만 남겨 보낸다.
// 남긴 audit의 details(위반 노드 selector·snippet 등)는 KWCAG 매핑과 리포트 화면에 쓴다.
// 각 audit이 어느 성능 지표를 얼마나 줄이는지(metricSavings)도 남겨, 리포트에서 지표 행과 원인 audit을 잇는다.
// 단, Lighthouse 리포트도 직접 보여 주지 않는 hidden 그룹(filmstrip·스크린샷·treemap·전체 요청 목록)의 details는
// 측정당 수백 KB를 차지하므로 버린다.
import type { Result } from "lighthouse";
import type { AuditRequestV1, AuditResultV1, Category } from "../messages.js";

/** audit.result에 담는 LHR 일부. 형식은 docs/architecture.md 4.7 참고 */
export interface TrimmedLhr {
  lighthouseVersion: string;
  fetchTime: string;
  requestedUrl: string | undefined;
  finalDisplayedUrl: string;
  runWarnings: string[];
  categories: Record<string, Pick<Result.Category, "id" | "title" | "score" | "auditRefs">>;
  categoryGroups: Record<string, Result.ReportGroup>;
  audits: Record<
    string,
    Pick<
      Result["audits"][string],
      | "id"
      | "title"
      | "description"
      | "score"
      | "scoreDisplayMode"
      | "numericValue"
      | "numericUnit"
      | "displayValue"
      | "metricSavings"
      | "details"
    >
  >;
}

/** details를 버리는 auditRef 그룹 */
const DETAILS_DROPPED_GROUPS = new Set(["hidden"]);

export function trimLhr(lhr: Result, categories: readonly Category[]): TrimmedLhr {
  const trimmed: TrimmedLhr = {
    lighthouseVersion: lhr.lighthouseVersion,
    fetchTime: lhr.fetchTime,
    requestedUrl: lhr.requestedUrl,
    finalDisplayedUrl: lhr.finalDisplayedUrl,
    runWarnings: lhr.runWarnings,
    categories: {},
    categoryGroups: {},
    audits: {},
  };

  for (const id of categories) {
    const category = lhr.categories[id];
    if (!category) continue;
    trimmed.categories[id] = {
      id: category.id,
      title: category.title,
      score: category.score,
      auditRefs: category.auditRefs,
    };
    for (const ref of category.auditRefs) {
      const audit = lhr.audits[ref.id];
      if (audit) {
        const { id, title, description, score, scoreDisplayMode } = audit;
        const { numericValue, numericUnit, displayValue, metricSavings } = audit;
        const details =
          ref.group && DETAILS_DROPPED_GROUPS.has(ref.group) ? undefined : audit.details;
        trimmed.audits[ref.id] = {
          id,
          title,
          description,
          score,
          scoreDisplayMode,
          numericValue,
          numericUnit,
          displayValue,
          metricSavings,
          details,
        };
      }
      const group = ref.group && lhr.categoryGroups?.[ref.group];
      if (ref.group && group) trimmed.categoryGroups[ref.group] = group;
    }
  }
  return trimmed;
}

/** 측정에 성공한 LHR로 SUCCESS 결과를 만든다. Lighthouse가 점수를 내지 못한 카테고리는 null이다 */
export function toSuccessResult(
  request: AuditRequestV1,
  lhr: Result,
  measuredAt: Date,
): AuditResultV1 {
  const scores: Partial<Record<Category, number | null>> = {};
  for (const id of request.categories) {
    scores[id] = lhr.categories[id]?.score ?? null;
  }
  return {
    version: 1,
    jobId: request.jobId,
    status: "SUCCESS",
    scores,
    // JSON으로 한 번 정규화해 undefined 필드를 없앤다 (스키마 검증·직렬화 결과를 같게)
    lhr: JSON.parse(JSON.stringify(trimLhr(lhr, request.categories))) as Record<string, unknown>,
    measuredAt: measuredAt.toISOString(),
  };
}

/** 측정을 끝내 성공하지 못했을 때의 FAILED 결과. FAILED에는 scores·lhr를 담지 않는다 */
export function toFailedResult(
  request: AuditRequestV1,
  code: string,
  message: string,
  measuredAt: Date,
): AuditResultV1 {
  return {
    version: 1,
    jobId: request.jobId,
    status: "FAILED",
    error: { code, message },
    measuredAt: measuredAt.toISOString(),
  };
}
