import { describe, expect, it } from "vitest";
import {
  displayUrl,
  formatCell,
  formatDateTime,
  formatElapsed,
  formatSavings,
  metricAbbreviation,
  runDescription,
} from "./format";

describe("displayUrl", () => {
  it("drops the scheme and trailing slash", () => {
    expect(displayUrl("https://example.com/")).toBe("example.com");
  });

  it("shows percent-encoded paths as readable text", () => {
    expect(displayUrl("https://ko.wikipedia.org/wiki/%EC%9B%B9_%EC%A0%91%EA%B7%BC%EC%84%B1")).toBe(
      "ko.wikipedia.org/wiki/웹_접근성",
    );
  });

  it("shortens long addresses in the middle", () => {
    const url = `https://shop.example.kr/${"a".repeat(100)}/end`;
    const shown = displayUrl(url, 40);
    expect(shown).toHaveLength(40);
    expect(shown.startsWith("shop.example.kr/")).toBe(true);
    expect(shown.endsWith("a/end")).toBe(true);
    expect(shown).toContain("…");
  });
});

describe("formatDateTime", () => {
  it("writes a Korean date in the browser time zone", () => {
    // vitest.config는 TZ를 Asia/Seoul로 둔다
    expect(formatDateTime("2026-12-10T05:32:00Z")).toBe("2026년 12월 10일 14:32");
  });
});

describe("formatElapsed", () => {
  it.each([
    [0, "0초"],
    [42_900, "42초"],
    [65_000, "1분 05초"],
  ])("writes %i ms as %s", (ms, text) => {
    expect(formatElapsed(ms)).toBe(text);
  });
});

describe("runDescription", () => {
  it("says the median run is stored when performance was measured", () => {
    expect(runDescription(["accessibility", "performance"])).toBe(
      "3회 측정 중 성능 점수가 가운데인 실행",
    );
    expect(runDescription(["accessibility"])).toBe("1회 측정");
  });
});

describe("formatCell", () => {
  it("formats numbers by the cell type or the column value type", () => {
    expect(formatCell({ type: "bytes", text: null, number: 181554 }, "bytes")).toBe("177.3KiB");
    expect(formatCell({ type: null, text: null, number: 1819.4 }, "timespanMs")).toBe(
      "1,819밀리초",
    );
    expect(formatCell({ type: "numeric", text: null, number: 0.0881 }, null)).toBe("0.088");
  });

  it("writes text cells as they are and empty cells as blank", () => {
    expect(formatCell({ type: "url", text: "https://a.example/x.css", number: null }, "url")).toBe(
      "https://a.example/x.css",
    );
    expect(formatCell({ type: null, text: null, number: null }, "timespanMs")).toBe("");
  });
});

describe("formatSavings", () => {
  it("writes milliseconds for timing metrics and a shift score for CLS", () => {
    expect(formatSavings("LCP", 8650)).toBe("8,650밀리초 단축 가능");
    expect(formatSavings("TBT", 349.6)).toBe("350밀리초 단축 가능");
    expect(formatSavings("CLS", 0.0512)).toBe("0.051 감소 가능");
  });

  it("returns null when Lighthouse did not estimate an amount", () => {
    expect(formatSavings("LCP", 0)).toBeNull();
  });
});

describe("metricAbbreviation", () => {
  it("names the five Lighthouse metrics and nothing else", () => {
    expect(metricAbbreviation("cumulative-layout-shift")).toBe("CLS");
    expect(metricAbbreviation("interactive")).toBeNull();
  });
});
