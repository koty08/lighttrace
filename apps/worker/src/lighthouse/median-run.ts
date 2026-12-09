// 같은 설정으로 여러 번 잰 결과 중 대표 실행을 고른다 (docs/architecture.md 5절).
// 카테고리별로 따로 중앙값을 내면 점수와 LHR(리포트 내용)이 서로 다른 실행에서 와 어긋나므로,
// 성능 점수가 가운데인 실행 하나를 골라 그 실행의 점수와 LHR을 함께 쓴다.
import type { Result } from "lighthouse";

/**
 * 성능 점수가 가운데인 실행을 돌려준다. 점수를 내지 못한 실행(null)은 가장 낮은 것으로 보고,
 * 개수가 짝수면 가운데 둘 중 낮은 쪽을 고른다. 점수가 같은 실행끼리는 잰 순서대로 줄 세운다.
 */
export function pickMedianRun(runs: readonly Result[]): Result {
  if (runs.length === 0) throw new Error("pickMedianRun: 실행 결과가 없습니다");
  const score = (lhr: Result) => lhr.categories.performance?.score ?? -1;
  // sort는 안정 정렬이라 점수가 같으면 잰 순서가 유지된다
  const sorted = [...runs].sort((a, b) => score(a) - score(b));
  return sorted[Math.floor((sorted.length - 1) / 2)]!;
}
