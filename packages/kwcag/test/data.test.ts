import { readFileSync } from "node:fs";
import { join } from "node:path";
import { Ajv2020 } from "ajv/dist/2020.js";
import addFormatsModule from "ajv-formats";
import { describe, expect, it } from "vitest";

// ajv-formats는 CommonJS라 NodeNext에서는 default import가 module.exports가 된다
const addFormats = addFormatsModule.default;

const root = join(import.meta.dirname, "..");

function readJson<T>(path: string): T {
  return JSON.parse(readFileSync(join(root, path), "utf8")) as T;
}

interface Item {
  id: string;
  name: string;
  requirement: string;
  automatedScope: string | null;
}
interface Kwcag {
  standard: { version: string };
  principles: { id: string; guidelines: { id: string; items: Item[] }[] }[];
}
interface MappedItem {
  id: string;
  relation: "violation" | "related";
}
interface Mapping {
  kwcag: string;
  lighthouse: string;
  audits: Record<string, { title: string; axeTags: string[] | null; items: MappedItem[] }>;
}

const kwcag = readJson<Kwcag>("data/kwcag-2.2.json");
const mapping = readJson<Mapping>("data/lighthouse-13.json");
const items = kwcag.principles.flatMap((p) => p.guidelines.flatMap((g) => g.items));
const audits = Object.entries(mapping.audits);

function validator(schema: string) {
  // automatedScope처럼 null을 허용하는 필드가 있어 union 타입을 켠다
  const ajv = new Ajv2020({ strict: true, allErrors: true, allowUnionTypes: true });
  addFormats(ajv);
  return ajv.compile(readJson<object>(`schemas/${schema}`));
}

describe("schemas", () => {
  it.each([
    ["kwcag.schema.json", "data/kwcag-2.2.json"],
    ["lighthouse-mapping.schema.json", "data/lighthouse-13.json"],
  ])("%s accepts %s", (schema, data) => {
    const validate = validator(schema);
    validate(readJson(data));
    expect(validate.errors ?? []).toEqual([]);
  });

  it("requires a note when an audit maps to no item", () => {
    const validate = validator("lighthouse-mapping.schema.json");
    const doc = structuredClone(mapping);
    doc.audits["meta-viewport"] = { title: "화면 확대 막지 않기", axeTags: null, items: [] };
    expect(validate(doc)).toBe(false);
  });
});

describe("KWCAG 2.2", () => {
  it("has 4 principles, 14 guidelines and 33 items as the standard says", () => {
    expect(kwcag.principles).toHaveLength(4);
    expect(kwcag.principles.flatMap((p) => p.guidelines)).toHaveLength(14);
    expect(items).toHaveLength(33);
  });

  it("numbers items under their guideline and principle", () => {
    for (const principle of kwcag.principles) {
      for (const guideline of principle.guidelines) {
        expect(guideline.id.startsWith(`${principle.id}.`)).toBe(true);
        for (const item of guideline.items) {
          expect(item.id.startsWith(`${guideline.id}.`)).toBe(true);
        }
      }
    }
    expect(new Set(items.map((item) => item.id)).size).toBe(items.length);
  });
});

describe("Lighthouse 13 mapping", () => {
  const itemIds = new Set(items.map((item) => item.id));

  it("maps to the KWCAG edition it names", () => {
    expect(mapping.kwcag).toBe(kwcag.standard.version);
    expect(mapping.lighthouse.split(".")[0]).toBe("13");
  });

  it("points only at items that exist, once per audit", () => {
    for (const [id, audit] of audits) {
      const ids = audit.items.map((item) => item.id);
      expect(
        ids.filter((item) => !itemIds.has(item)),
        id,
      ).toEqual([]);
      expect(new Set(ids).size, id).toBe(ids.length);
    }
  });

  // 통과·실패를 내는 자동 검사는 axe 규칙이다. relation(위반·참고)과 가중치는 보지 않는다.
  // axe 규칙이 없는 manual audit만 이어진 검사항목은 자동 검사가 닿지 않는다
  it("describes the automated scope exactly for items an axe audit reaches", () => {
    const reached = new Set(
      audits
        .filter(([, audit]) => audit.axeTags !== null)
        .flatMap(([, audit]) => audit.items.map((item) => item.id)),
    );
    const described = new Set(
      items.filter((item) => item.automatedScope !== null).map((item) => item.id),
    );
    expect([...described].sort()).toEqual([...reached].sort());
  });

  // README "매핑 기준": best-practice·experimental·AAA 규칙과 manual audit은 위반으로 세지 않는다
  const relatedOnlyTags = ["best-practice", "experimental", "wcag2aaa"];

  it("links best-practice, experimental, AAA and manual audits only as related", () => {
    for (const [id, audit] of audits) {
      const strong = audit.items.filter((item) => item.relation === "violation");
      if (audit.axeTags === null || audit.axeTags.some((tag) => relatedOnlyTags.includes(tag))) {
        expect(strong, id).toEqual([]);
      }
    }
  });
});
