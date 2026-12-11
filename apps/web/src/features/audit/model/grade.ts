/** 등급 구간은 Lighthouse와 같다: 0–49 나쁨, 50–89 보통, 90–100 좋음 */
export type Grade = "good" | "average" | "poor";

export const GRADE_LABEL: Record<Grade, string> = {
  good: "좋음",
  average: "보통",
  poor: "나쁨",
};

/** 등급 글자 색 (`@theme` 토큰). 색 옆에는 늘 GRADE_LABEL 글자를 둔다 */
export const GRADE_COLOR: Record<Grade, string> = {
  good: "text-grade-good",
  average: "text-grade-average",
  poor: "text-grade-poor",
};

/** points는 0~100 점수 */
export function gradeOf(points: number): Grade {
  if (points >= 90) {
    return "good";
  }
  return points >= 50 ? "average" : "poor";
}
