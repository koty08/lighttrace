// 테스트용 최소 LHR. 실제 LHR의 일부 필드만 담는다.
import type { Result } from "lighthouse";

export function sampleLhr(): Result {
  return {
    lighthouseVersion: "13.7.0",
    fetchTime: "2026-12-08T09:01:10.000Z",
    requestedUrl: "https://example.com/",
    finalDisplayedUrl: "https://example.com/",
    runWarnings: [],
    configSettings: {},
    categories: {
      accessibility: {
        id: "accessibility",
        title: "Accessibility",
        score: 0.78,
        auditRefs: [
          { id: "image-alt", weight: 10, group: "a11y-names-labels" },
          { id: "html-has-lang", weight: 7, group: "a11y-language" },
        ],
      },
      performance: {
        id: "performance",
        title: "Performance",
        score: null,
        auditRefs: [{ id: "first-contentful-paint", weight: 10, group: "metrics" }],
      },
    },
    categoryGroups: {
      "a11y-names-labels": { title: "Names and labels" },
      "a11y-language": { title: "Internationalization and localization" },
      metrics: { title: "Metrics" },
    },
    audits: {
      "image-alt": {
        id: "image-alt",
        title: "Image elements do not have `[alt]` attributes",
        description: "Informative elements should aim for short, descriptive alternate text.",
        score: 0,
        scoreDisplayMode: "binary",
        details: {
          type: "table",
          headings: [],
          items: [{ node: { type: "node", selector: "body > img", snippet: '<img src="a.png">' } }],
        },
      },
      "html-has-lang": {
        id: "html-has-lang",
        title: "`<html>` element has a `[lang]` attribute",
        description: "If a page doesn't specify a lang attribute, ...",
        score: 1,
        scoreDisplayMode: "binary",
      },
      "first-contentful-paint": {
        id: "first-contentful-paint",
        title: "First Contentful Paint",
        description: "...",
        score: 0.9,
        scoreDisplayMode: "numeric",
      },
    },
  } as unknown as Result;
}
