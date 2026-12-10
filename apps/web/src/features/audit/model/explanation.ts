/** axe가 만든 위반 설명(`explanation`)의 한 묶음. 머리말("Fix all of the following:")과 고칠 조건 목록 */
export interface ExplanationGroup {
  /** 머리말. axe의 정해진 머리말이면 한국어로 바꾼다. 머리말 없이 조건만 있으면 null */
  heading: string | null;
  /** 머리말이 axe 원문(영어)인지. 한국어로 바꿨으면 false */
  headingInEnglish: boolean;
  /** 고칠 조건. axe가 영어로 쓴 문장 그대로다 */
  items: string[];
}

const HEADINGS: Record<string, string> = {
  "Fix all of the following:": "다음을 모두 고치세요",
  "Fix any of the following:": "다음 중 하나를 고치세요",
};

/**
 * axe explanation을 머리말과 조건 목록으로 나눈다. 형식은 빈 줄로 나뉜 묶음마다
 * 들여쓰지 않은 머리말 한 줄(콜론으로 끝남)과 두 칸 들여쓴 조건 줄들이다.
 * 이 형식이 아닌 줄은 머리말 없는 조건으로 둔다
 */
export function parseExplanation(text: string): ExplanationGroup[] {
  return text
    .split(/\n\s*\n/)
    .map((block) => block.split("\n").filter((line) => line.trim() !== ""))
    .filter((lines) => lines.length > 0)
    .map((lines) => {
      const [first, ...rest] = lines as [string, ...string[]];
      const isHeading = !/^\s/.test(first) && first.trimEnd().endsWith(":") && rest.length > 0;
      if (!isHeading) {
        return { heading: null, headingInEnglish: false, items: lines.map((line) => line.trim()) };
      }
      const heading = first.trim();
      const translated = HEADINGS[heading];
      return {
        heading: translated ?? heading,
        headingInEnglish: translated === undefined,
        items: rest.map((line) => line.trim()),
      };
    });
}
