import type { ReactNode } from "react";

/** 장부 모양의 표(리포트의 감점 장부·KWCAG 검사항목 표, 측정 요청 화면의 예시 장부·최근 측정 표)가 함께 쓰는 칸 스타일 */
export const numeric = "text-right whitespace-nowrap";
export const cell = "border-b border-rule-soft px-2 py-[11px] align-baseline sm:px-3";
export const head =
  "border-b border-ink px-2 py-2.5 text-left text-xs font-medium text-ink-muted sm:px-3";
/** 합계 행 칸. 굵은 아래 괘선으로 장부를 닫는다 */
export const totalCell = "border-b-2 border-ink px-2 py-3 align-baseline sm:px-3";

/*
 * 좁은 화면에서 접는 열(순번, KWCAG, 위반 요소·측정값). display:none으로 빼면 펼친 상세 행의 colSpan이
 * 실제 열 수보다 커져 열이 밀린다. 그래서 열은 늘 두고 너비와 좌우 여백만 0으로 접으며,
 * 칸의 내용은 Folded로 감싸 접혔을 때 화면 읽기 프로그램에만 남긴다(표 구조가 화면 너비와 관계없이 같다)
 */
export const foldSm = "max-sm:w-0 max-sm:px-0!";
export const foldMd = "max-md:w-0 max-md:px-0!";

export function Folded({ below, children }: { below: "sm" | "md"; children: ReactNode }) {
  return <span className={below === "sm" ? "max-sm:sr-only" : "max-md:sr-only"}>{children}</span>;
}
