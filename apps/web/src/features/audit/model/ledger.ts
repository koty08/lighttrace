import type { components } from "../../../shared/api/schema";

export type Category = components["schemas"]["CategoryResponse"];
export type Deduction = components["schemas"]["DeductionResponse"];

/** 장부 한 행. 감점과 잔액은 0.1점 단위 정수(tenths)로 계산해 부동소수 오차 없이 더하고 뺀다 */
export interface LedgerEntry {
  deduction: Deduction;
  /** 화면에 보이는 감점(0.1점 단위). 점수를 내지 못한 audit은 null */
  tenths: number | null;
  /** 이 행까지 뺀 잔액(0.1점 단위). 카테고리 점수가 없으면 null */
  balanceTenths: number | null;
}

export interface Ledger {
  entries: LedgerEntry[];
  /** 카테고리 점수(0~100 정수). Lighthouse가 점수를 내지 못했으면 null */
  score: number | null;
  /** 감점 합계(0.1점 단위) */
  totalTenths: number;
  /**
   * 합계를 점수에 맞추느라 옮긴 감점(0.1점 단위). Lighthouse가 카테고리 점수를 반올림해 생기는 차이다.
   * 양수면 반올림한 감점보다 더 뺐고, 음수면 덜 뺐다
   */
  adjustmentTenths: number;
}

const FULL_TENTHS = 1000;

/** api 점수(0~1)를 화면 점수(0~100 정수)로 바꾼다. Lighthouse 카테고리 점수는 소수 둘째 자리까지다 */
export function toPoints(score: number | null): number | null {
  return score === null ? null : Math.round(score * 100);
}

/**
 * 감점 장부를 만든다. 감점은 0.1점 단위로 반올림하되, 최대잔여법으로 합계가 정확히 100 − 점수가 되게 나눈다.
 * 그래서 모든 행에서 잔액 = 앞 행 잔액 − 감점이 맞고, 마지막 잔액이 점수와 같다.
 *
 * Lighthouse는 카테고리 점수를 소수 둘째 자리로 반올림하므로 원래 감점 합계와 100 − 점수는 0.5점 이내로 어긋난다.
 * 그 차이를 소수 부분이 큰 행부터(빼야 하면 작은 행부터) 0.1점씩 옮겨 맞춘다.
 */
export function buildLedger(category: Category): Ledger {
  const score = toPoints(category.score);
  const deductions = category.deductions;

  if (score === null) {
    // 오류 audit이 있어 Lighthouse가 점수를 내지 않았다. 맞출 합계가 없으니 행마다 반올림만 하고 잔액은 두지 않는다
    const entries = deductions.map((deduction) => ({
      deduction,
      tenths: deduction.deduction === null ? null : Math.round(deduction.deduction * 10),
      balanceTenths: null,
    }));
    const totalTenths = sum(entries.map((entry) => entry.tenths ?? 0));
    return { entries, score, totalTenths, adjustmentTenths: 0 };
  }

  const raw = deductions.map((deduction) =>
    deduction.deduction === null ? null : deduction.deduction * 10,
  );
  const tenths = apportion(raw, FULL_TENTHS - score * 10);

  let balance = FULL_TENTHS;
  const entries = deductions.map((deduction, index) => {
    const value = tenths[index] ?? null;
    if (value !== null) {
      balance -= value;
    }
    return { deduction, tenths: value, balanceTenths: balance };
  });
  const roundedTenths = Math.round(sum(raw.map((value) => value ?? 0)));
  return {
    entries,
    score,
    totalTenths: FULL_TENTHS - balance,
    adjustmentTenths: FULL_TENTHS - balance - roundedTenths,
  };
}

/**
 * 최대잔여법. raw(0.1점 단위 실수)를 내림한 뒤, 합계가 target이 될 때까지 소수 부분이 큰 값부터 1씩 올린다.
 * 내림 합계가 target보다 크면 소수 부분이 작은 값부터 1씩 내린다(0 아래로는 내리지 않는다). 동점이면 앞 행이 먼저다.
 */
export function apportion(raw: (number | null)[], target: number): (number | null)[] {
  const result = raw.map((value) => (value === null ? null : Math.floor(value + 1e-9)));
  const candidates = raw
    .map((value, index) => ({
      index,
      remainder: value === null ? -1 : value - (result[index] ?? 0),
    }))
    .filter((candidate) => raw[candidate.index] !== null);
  if (candidates.length === 0) {
    return result;
  }

  let diff = target - sum(result.map((value) => value ?? 0));
  const up = [...candidates].sort((a, b) => b.remainder - a.remainder || a.index - b.index);
  const down = [...candidates].sort((a, b) => a.remainder - b.remainder || a.index - b.index);
  for (let step = 0; diff !== 0 && step < candidates.length * 20; step++) {
    if (diff > 0) {
      const { index } = up[step % up.length]!;
      result[index] = (result[index] ?? 0) + 1;
      diff--;
    } else {
      const { index } = down[step % down.length]!;
      if ((result[index] ?? 0) > 0) {
        result[index] = (result[index] ?? 0) - 1;
        diff++;
      }
    }
  }
  return result;
}

/** 0.1점 단위 정수를 "93.9"처럼 쓴다 */
export function formatTenths(tenths: number): string {
  return (tenths / 10).toFixed(1);
}

function sum(values: number[]): number {
  return values.reduce((total, value) => total + value, 0);
}
