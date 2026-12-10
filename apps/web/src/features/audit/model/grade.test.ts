import { describe, expect, it } from "vitest";
import { gradeOf } from "./grade";

describe("gradeOf", () => {
  it.each([
    [0, "poor"],
    [49, "poor"],
    [50, "average"],
    [89, "average"],
    [90, "good"],
    [100, "good"],
  ] as const)("grades %i as %s like Lighthouse", (points, grade) => {
    expect(gradeOf(points)).toBe(grade);
  });
});
