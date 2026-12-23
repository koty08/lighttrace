import type { components } from "../../../shared/api/schema";

export type Kwcag = components["schemas"]["KwcagResponse"];
export type KwcagItem = components["schemas"]["KwcagItemResponse"];
export type KwcagLinkedAudit = components["schemas"]["KwcagLinkedAuditResponse"];
export type KwcagUnmappedAudit = components["schemas"]["KwcagUnmappedAuditResponse"];
export type KwcagLink = components["schemas"]["KwcagLinkResponse"];
export type ItemStatus = KwcagItem["status"];
export type Outcome = KwcagLinkedAudit["outcome"];

/** 리포트 탭과 search params의 category 값. 측정 카테고리(accessibility 등)와 겹치지 않는다 */
export const KWCAG_TAB = "kwcag";

/**
 * 검사항목 상태의 글자. 자동 검사는 일부만 확인하므로 "준수·통과"라고 쓰지 않는다 (architecture.md 4.12).
 * 순서는 상태 요약 줄의 순서다
 */
export const STATUS_LABEL: Record<ItemStatus, string> = {
  VIOLATION: "위반",
  ERROR: "판정 못 함",
  REVIEW: "확인 권장",
  NO_ISSUE_FOUND: "발견 없음",
  NOT_APPLICABLE: "해당 요소 없음",
  NOT_CHECKED: "자동 검사 안 함",
};

export const OUTCOME_LABEL: Record<Outcome, string> = {
  FAILED: "실패",
  ERROR: "오류",
  PASSED: "문제 없음",
  NOT_APPLICABLE: "해당 요소 없음",
  MANUAL: "직접 확인",
  INFORMATIVE: "참고 정보",
};

export function allItems(kwcag: Kwcag): KwcagItem[] {
  return kwcag.principles.flatMap((principle) =>
    principle.guidelines.flatMap((guideline) => guideline.items),
  );
}

/** 상태별 검사항목 수. 상태 요약 줄과 탭·점수 칸의 건수가 같은 값을 쓴다 */
export function statusCounts(kwcag: Kwcag): Record<ItemStatus, number> {
  const counts: Record<ItemStatus, number> = {
    VIOLATION: 0,
    ERROR: 0,
    REVIEW: 0,
    NO_ISSUE_FOUND: 0,
    NOT_APPLICABLE: 0,
    NOT_CHECKED: 0,
  };
  for (const item of allItems(kwcag)) {
    counts[item.status] += 1;
  }
  return counts;
}

/** 자동 검사가 일부라도 확인하는 검사항목 수 (매핑에 자동 검사 범위를 적은 것) */
export function automatedItemCount(kwcag: Kwcag): number {
  return allItems(kwcag).filter((item) => item.automatedScope !== null).length;
}

/** 검사항목 번호 → 이름. 장부의 KWCAG 열이 화면 읽기 프로그램에 이름을 함께 알린다 */
export function itemNames(kwcag: Kwcag | null): ReadonlyMap<string, string> {
  return new Map(kwcag ? allItems(kwcag).map((item) => [item.id, item.name]) : []);
}

export interface FoundNodes {
  /** 요소 수를 아는 실패 audit의 위반 요소 합 */
  count: number;
  /** 실패한 audit 모두 요소 수를 남겼는지. 요소를 남기지 않는 hidden 그룹 audit이 섞이면 false */
  complete: boolean;
}

/** 검사항목 행의 발견 요소: 실패한 audit의 위반 요소 합. 실패한 audit이 없으면 null(빈 칸) */
export function foundNodes(item: KwcagItem): FoundNodes | null {
  const failed = item.audits.filter((audit) => audit.outcome === "FAILED");
  if (failed.length === 0) {
    return null;
  }
  return {
    count: failed.reduce((total, audit) => total + (audit.nodeCount ?? 0), 0),
    complete: failed.every((audit) => audit.nodeCount !== null),
  };
}

/**
 * 발견 요소 칸의 글자. 요소를 하나도 모르면 "—", 일부만 알면 "18 이상"처럼 아는 수가 전부가 아님을 적는다
 */
export function formatFoundNodes(found: FoundNodes | null): string {
  if (found === null) {
    return "";
  }
  if (found.complete) {
    return String(found.count);
  }
  return found.count === 0 ? "—" : `${found.count} 이상`;
}

/**
 * 장부의 검사항목 번호를 눌렀을 때만 검사항목 탭이 그 항목으로 포커스를 옮기도록 남기는 표시.
 * 공유 링크를 처음 열거나 뒤로·앞으로 가서 탭이 열릴 때는 포커스를 옮기지 않는다(접근성 탭의 open과 같다)
 */
let pendingFocus: string | null = null;

export function requestItemFocus(itemId: string): void {
  pendingFocus = itemId;
}

/** 남겨 둔 표시가 이 검사항목이면 꺼내고 true. 한 번 꺼내면 지운다 */
export function takeItemFocus(itemId: string | undefined): boolean {
  const requested = pendingFocus !== null && pendingFocus === itemId;
  pendingFocus = null;
  return requested;
}

/** 매핑하지 않은 audit 중 화면에 한 줄씩 보여 줄 것: 실패·오류이거나, 매핑에 아예 없는 것 */
export function notableUnmapped(kwcag: Kwcag): KwcagUnmappedAudit[] {
  return kwcag.unmappedAudits.filter(
    (audit) =>
      audit.outcome === "FAILED" || audit.outcome === "ERROR" || audit.reason === "NOT_IN_MAPPING",
  );
}

/** 측정의 Lighthouse 버전에서 메이저만 (예: "13.7.0" → "13") */
export function majorOf(version: string): string {
  return version.split(".")[0] ?? version;
}
