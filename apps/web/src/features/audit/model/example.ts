import type { Category } from "./ledger";

/**
 * 측정 요청 화면에서 리포트 읽는 법을 보여 주는 예시. 실제 측정(www.naver.com, 2026-12-10, Lighthouse 13.7.0)의
 * 접근성 리포트를 그대로 옮겼다. 감점 5건을 모두 담아 장부가 100.0에서 실제 점수 85.0까지 닿는다
 */
export const EXAMPLE_REPORT = {
  url: "https://www.naver.com",
  measuredAt: "2026-12-10T09:59:15.783Z",
  category: {
    id: "accessibility",
    title: "접근성",
    score: 0.85,
    passedCount: 25,
    deductions: [
      {
        id: "aria-required-children",
        title:
          "하위 요소에 특정 `[role]`을(를) 포함해야 하는 ARIA `[role]` 지원 요소에 일부 또는 전체 하위 요소가 누락되었습니다.",
        score: 0,
        scoreDisplayMode: "binary",
        weight: 10,
        deduction: 4.5455,
        nodeCount: 1,
        displayValue: null,
      },
      {
        id: "meta-viewport",
        title:
          '`[user-scalable="no"]`이(가) `<meta name="viewport">` 요소에서 사용되거나 `[maximum-scale]` 속성이 5보다 작음',
        score: 0,
        scoreDisplayMode: "binary",
        weight: 10,
        deduction: 4.5455,
        nodeCount: 1,
        displayValue: null,
      },
      {
        id: "link-name",
        title: "링크에 인식 가능한 이름이 포함되어 있지 않습니다",
        score: 0,
        scoreDisplayMode: "binary",
        weight: 7,
        deduction: 3.1818,
        nodeCount: 18,
        displayValue: null,
      },
      {
        id: "heading-order",
        title: "제목 요소가 내림차순으로 표시되지 않음",
        score: 0,
        scoreDisplayMode: "binary",
        weight: 3,
        deduction: 1.3636,
        nodeCount: 1,
        displayValue: null,
      },
      {
        id: "landmark-one-main",
        title: "문서에 주요 랜드마크가 없습니다.",
        score: 0,
        scoreDisplayMode: "binary",
        weight: 3,
        deduction: 1.3636,
        nodeCount: 1,
        displayValue: null,
      },
    ],
    suggestions: [],
    metrics: [],
  } satisfies Category,
};
