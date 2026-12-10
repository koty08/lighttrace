import { describe, expect, it } from "vitest";
import { parseExplanation } from "./explanation";

describe("parseExplanation", () => {
  it("splits axe groups into a translated heading and its conditions", () => {
    const text =
      "Fix all of the following:\n  Element is in tab order\n\nFix any of the following:\n  aria-label attribute does not exist\n  Element has no title attribute";
    expect(parseExplanation(text)).toEqual([
      {
        heading: "다음을 모두 고치세요",
        headingInEnglish: false,
        items: ["Element is in tab order"],
      },
      {
        heading: "다음 중 하나를 고치세요",
        headingInEnglish: false,
        items: ["aria-label attribute does not exist", "Element has no title attribute"],
      },
    ]);
  });

  it("keeps an unknown heading in English", () => {
    expect(parseExplanation("Something else:\n  a condition")).toEqual([
      { heading: "Something else:", headingInEnglish: true, items: ["a condition"] },
    ]);
  });

  it("treats text without the group format as plain conditions", () => {
    expect(parseExplanation("Element has insufficient color contrast")).toEqual([
      {
        heading: null,
        headingInEnglish: false,
        items: ["Element has insufficient color contrast"],
      },
    ]);
  });
});
