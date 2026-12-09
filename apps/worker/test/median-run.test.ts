import type { Result } from "lighthouse";
import { describe, expect, it } from "vitest";
import { pickMedianRun } from "../src/lighthouse/median-run.js";
import { sampleLhr } from "./fixtures/lhr.js";

function run(name: string, performance: number | null): Result {
  const lhr = sampleLhr();
  lhr.categories.performance!.score = performance;
  lhr.fetchTime = name;
  return lhr;
}

const pick = (...runs: Result[]) => pickMedianRun(runs).fetchTime;

describe("pickMedianRun", () => {
  it("picks the run with the middle performance score", () => {
    expect(pick(run("a", 0.9), run("b", 0.5), run("c", 0.7))).toBe("c");
    expect(pick(run("a", 0.5), run("b", 0.7), run("c", 0.9))).toBe("b");
  });

  it("treats a run without a performance score as the lowest", () => {
    expect(pick(run("a", null), run("b", 0.9), run("c", 0.6))).toBe("c");
    expect(pick(run("a", null), run("b", null), run("c", 0.6))).toBe("b");
  });

  it("picks the lower middle run for an even number of runs", () => {
    expect(pick(run("a", 0.9), run("b", 0.5), run("c", 0.7), run("d", 0.6))).toBe("d");
  });

  it("picks the earlier run on equal scores", () => {
    expect(pick(run("a", 0.8), run("b", 0.8), run("c", 0.8))).toBe("b");
    expect(pick(run("a", 0.7), run("b", 0.7))).toBe("a");
  });

  it("returns the only run", () => {
    expect(pick(run("a", 0.4))).toBe("a");
  });

  it("throws without runs", () => {
    expect(() => pickMedianRun([])).toThrow();
  });
});
