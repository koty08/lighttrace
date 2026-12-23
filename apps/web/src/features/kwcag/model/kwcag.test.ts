import { describe, expect, it } from "vitest";
import { foundNodes, formatFoundNodes } from "./kwcag";
import type { KwcagItem, KwcagLinkedAudit } from "./kwcag";

function audit(overrides: Partial<KwcagLinkedAudit>): KwcagLinkedAudit {
  return {
    id: "image-alt",
    title: "이미지의 대체 텍스트 제공",
    relation: "VIOLATION",
    basis: "WCAG 1.1.1",
    outcome: "FAILED",
    score: 0,
    nodeCount: 2,
    deduction: 1,
    ...overrides,
  };
}

function item(audits: KwcagLinkedAudit[]): KwcagItem {
  return {
    id: "5.1.1",
    name: "적절한 대체 텍스트 제공",
    requirement: "",
    automatedScope: null,
    status: "VIOLATION",
    audits,
  };
}

describe("found nodes", () => {
  it("adds the elements of failed audits only", () => {
    const found = foundNodes(
      item([
        audit({ nodeCount: 2 }),
        audit({ id: "link-name", nodeCount: 18 }),
        audit({ id: "button-name", outcome: "PASSED", nodeCount: 0 }),
      ]),
    );
    expect(formatFoundNodes(found)).toBe("20");
  });

  it("is blank when nothing failed", () => {
    expect(formatFoundNodes(foundNodes(item([audit({ outcome: "PASSED" })])))).toBe("");
  });

  it("says the count is a floor when a failed audit kept no elements", () => {
    const found = foundNodes(
      item([audit({ nodeCount: 3 }), audit({ id: "hidden", nodeCount: null })]),
    );
    expect(formatFoundNodes(found)).toBe("3 이상");
  });

  it("shows a dash when no failed audit kept its elements", () => {
    expect(formatFoundNodes(foundNodes(item([audit({ nodeCount: null })])))).toBe("—");
  });
});
