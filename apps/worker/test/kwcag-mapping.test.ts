// 설치된 Lighthouse가 KWCAG 매핑(packages/kwcag)을 만들 때 확인한 것과 같은지 본다.
// Lighthouse를 올려 접근성 audit이 늘거나 줄거나 axe 규칙의 WCAG 태그가 바뀌면 이 테스트가 실패한다.
// 고치는 법은 packages/kwcag/README.md
import { readFileSync } from "node:fs";
import { createRequire } from "node:module";
import defaultConfig from "lighthouse/core/config/default-config.js";
import { describe, expect, it } from "vitest";

interface Mapping {
  lighthouse: string;
  axeCore: string;
  audits: Record<string, { axeTags: string[] | null }>;
}

interface AxeRule {
  ruleId: string;
  tags: string[];
}

const require = createRequire(import.meta.url);
const mapping = JSON.parse(
  readFileSync(require.resolve("@lighttrace/kwcag/lighthouse-13.json"), "utf8"),
) as Mapping;

// axe-core는 Lighthouse가 의존하는 판을 쓴다 (worker의 직접 의존성이 아니다)
const lighthouseRequire = createRequire(require.resolve("lighthouse"));
const axe = lighthouseRequire("axe-core") as { version: string; getRules(): AxeRule[] };
const lighthouseVersion = (
  JSON.parse(readFileSync(require.resolve("lighthouse/package.json"), "utf8")) as {
    version: string;
  }
).version;

/** 매핑 스냅샷에 남기는 axe 태그. WCAG 레벨·성공기준과 best-practice·experimental */
const TAG = /^(wcag\d+a{1,3}|wcag\d{3,4}|best-practice|experimental)$/;

const auditRefs = defaultConfig.categories?.accessibility?.auditRefs ?? [];
const installed = auditRefs.map((ref) => ref.id);
const mapped = Object.keys(mapping.audits);

describe("KWCAG mapping against the installed Lighthouse", () => {
  it("was made for this Lighthouse major version", () => {
    expect(lighthouseVersion.split(".")[0]).toBe(mapping.lighthouse.split(".")[0]);
  });

  it("covers exactly the accessibility audits Lighthouse runs", () => {
    expect(installed.length).toBeGreaterThan(0);
    const added = installed.filter((id) => !mapped.includes(id));
    const removed = mapped.filter((id) => !installed.includes(id));
    expect({ added, removed }).toEqual({ added: [], removed: [] });
  });

  // 태그 순서만 바뀐 것은 판단을 다시 할 일이 아니므로 정렬해 비교한다
  it("matches the WCAG tags of each axe rule", () => {
    const rules = new Map(axe.getRules().map((rule) => [rule.ruleId, rule]));
    const sorted = (tags: string[] | null) => (tags ? [...tags].sort() : null);
    const changed = installed.flatMap((id) => {
      const rule = rules.get(id);
      const actual = rule ? rule.tags.filter((tag) => TAG.test(tag)) : null;
      const expected = mapping.audits[id]?.axeTags ?? null;
      return JSON.stringify(sorted(actual)) === JSON.stringify(sorted(expected))
        ? []
        : [{ id, expected, actual }];
    });
    expect(changed, `axe-core ${axe.version}, 매핑은 ${mapping.axeCore}`).toEqual([]);
  });
});
