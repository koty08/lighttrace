import { describe, expect, it } from "vitest";
import { parseInline } from "./inline";

describe("parseInline", () => {
  it("splits code and links out of Lighthouse text", () => {
    expect(
      parseInline(
        '`[user-scalable="no"]`이 쓰였습니다. [자세히 알아보기](https://web.dev/meta-viewport)',
      ),
    ).toEqual([
      { kind: "code", text: '[user-scalable="no"]' },
      { kind: "text", text: "이 쓰였습니다. " },
      { kind: "link", text: "자세히 알아보기", href: "https://web.dev/meta-viewport" },
    ]);
  });

  it("keeps links that are not http or https as plain text", () => {
    expect(parseInline("[누르기](javascript:void0)")).toEqual([{ kind: "text", text: "누르기" }]);
  });

  it("returns plain text untouched", () => {
    expect(parseInline("문서에 주요 랜드마크가 없습니다.")).toEqual([
      { kind: "text", text: "문서에 주요 랜드마크가 없습니다." },
    ]);
  });
});
