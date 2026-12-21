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
        title: "역할에 필요한 하위 역할 포함",
        score: 0,
        scoreDisplayMode: "binary",
        weight: 10,
        deduction: 4.5455,
        nodeCount: 1,
        displayValue: null,
        kwcag: { items: [{ id: "8.2.1", relation: "VIOLATION" }], unmappedReason: null },
      },
      {
        id: "meta-viewport",
        title: "화면 확대 막지 않기",
        score: 0,
        scoreDisplayMode: "binary",
        weight: 10,
        deduction: 4.5455,
        nodeCount: 1,
        displayValue: null,
        kwcag: { items: [], unmappedReason: "NO_KWCAG_ITEM" },
      },
      {
        id: "link-name",
        title: "링크의 이름 제공",
        score: 0,
        scoreDisplayMode: "binary",
        weight: 7,
        deduction: 3.1818,
        nodeCount: 18,
        displayValue: null,
        kwcag: {
          items: [
            { id: "6.4.3", relation: "VIOLATION" },
            { id: "5.1.1", relation: "VIOLATION" },
          ],
          unmappedReason: null,
        },
      },
      {
        id: "heading-order",
        title: "제목 단계를 건너뛰지 않고 차례대로 사용",
        score: 0,
        scoreDisplayMode: "binary",
        weight: 3,
        deduction: 1.3636,
        nodeCount: 1,
        displayValue: null,
        kwcag: { items: [{ id: "6.4.2", relation: "RELATED" }], unmappedReason: null },
      },
      {
        id: "landmark-one-main",
        title: "주요 콘텐츠 영역(`<main>`) 제공",
        score: 0,
        scoreDisplayMode: "binary",
        weight: 3,
        deduction: 1.3636,
        nodeCount: 1,
        displayValue: null,
        kwcag: { items: [], unmappedReason: "NO_KWCAG_ITEM" },
      },
    ],
    suggestions: [],
    metrics: [],
  } satisfies Category,
};
