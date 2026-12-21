import { describe, expect, it } from "vitest";
import { apportion, buildLedger, formatTenths } from "./ledger";
import type { Category, Deduction } from "./ledger";

function deduction(
  id: string,
  value: number | null,
  overrides: Partial<Deduction> = {},
): Deduction {
  return {
    id,
    title: id,
    score: value === null ? null : 0,
    scoreDisplayMode: value === null ? "error" : "binary",
    weight: 1,
    deduction: value,
    nodeCount: 0,
    displayValue: null,
    kwcag: null,
    ...overrides,
  };
}

function category(score: number | null, deductions: Deduction[]): Category {
  return {
    id: "accessibility",
    title: "접근성",
    score,
    passedCount: 10,
    deductions,
    suggestions: [],
    metrics: [],
  };
}

describe("apportion", () => {
  it("rounds up the largest remainders until the total reaches the target", () => {
    // 내림 합계 17.9 → 소수 부분이 가장 큰 6.14가 6.2로 올라가 합계 18.0
    expect(apportion([61.4, 43.3, 75.3], 180)).toEqual([62, 43, 75]);
  });

  it("rounds down the smallest remainders when the floors exceed the target", () => {
    // Lighthouse 반올림으로 원래 합계(18.4)가 100 − 점수(18)보다 클 수 있다
    expect(apportion([61.9, 61.1, 61.0], 180)).toEqual([60, 60, 60]);
  });

  it("keeps rows that could not be scored as null", () => {
    expect(apportion([null, 50.5, 49.5], 100)).toEqual([null, 51, 49]);
  });

  it("does not take a row below zero", () => {
    expect(apportion([0.2, 10.0], 9)).toEqual([0, 9]);
  });
});

describe("buildLedger", () => {
  it("makes every balance equal the previous balance minus the deduction and ends on the score", () => {
    const ledger = buildLedger(
      category(0.82, [
        deduction("image-alt", 6.14),
        deduction("color-contrast", 4.33),
        deduction("button-name", 3.21),
        deduction("label", 2.57),
        deduction("link-name", 1.79),
      ]),
    );

    expect(ledger.score).toBe(82);
    expect(ledger.totalTenths).toBe(180);
    let balance = 1000;
    for (const entry of ledger.entries) {
      balance -= entry.tenths ?? 0;
      expect(entry.balanceTenths).toBe(balance);
    }
    expect(balance).toBe(820);
    expect(ledger.entries.map((entry) => formatTenths(entry.tenths ?? 0))).toEqual([
      "6.1",
      "4.3",
      "3.2",
      "2.6",
      "1.8",
    ]);
  });

  it("starts and ends at 100 when nothing was deducted", () => {
    const ledger = buildLedger(category(1, []));
    expect(ledger).toEqual({ entries: [], score: 100, totalTenths: 0, adjustmentTenths: 0 });
  });

  it("reports how much was moved to match a score Lighthouse rounded", () => {
    // 실제 측정(성능 56점): 감점 합계 43.7, 100 − 점수 = 44.0
    const ledger = buildLedger(
      category(0.56, [
        deduction("lcp", 25),
        deduction("fcp", 7.4),
        deduction("si", 7.1),
        deduction("tbt", 4.2),
      ]),
    );
    expect(ledger.totalTenths).toBe(440);
    expect(ledger.adjustmentTenths).toBe(3);
  });

  it("leaves balances empty when Lighthouse could not score the category", () => {
    const ledger = buildLedger(
      category(null, [deduction("largest-contentful-paint", null), deduction("speed-index", 3.24)]),
    );

    expect(ledger.score).toBeNull();
    expect(ledger.entries.map((entry) => [entry.tenths, entry.balanceTenths])).toEqual([
      [null, null],
      [32, null],
    ]);
  });
});
