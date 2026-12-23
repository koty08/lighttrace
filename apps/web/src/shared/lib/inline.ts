/** Lighthouse 문구(제목·설명)에 들어 있는 마크다운 조각: `코드`와 [링크](주소) */
export type InlinePart =
  | { kind: "text"; text: string }
  | { kind: "code"; text: string }
  | { kind: "link"; text: string; href: string };

const TOKEN = /`([^`]+)`|\[([^\]]+)\]\(([^)\s]+)\)/g;

/** 문구를 조각으로 나눈다. http·https가 아닌 링크는 글자로만 남긴다 */
export function parseInline(source: string): InlinePart[] {
  const parts: InlinePart[] = [];
  let last = 0;
  for (const match of source.matchAll(TOKEN)) {
    if (match.index > last) {
      parts.push({ kind: "text", text: source.slice(last, match.index) });
    }
    const [, code, linkText, href] = match;
    if (code !== undefined) {
      parts.push({ kind: "code", text: code });
    } else if (linkText !== undefined && href !== undefined) {
      parts.push(
        /^https?:\/\//.test(href)
          ? { kind: "link", text: linkText, href }
          : { kind: "text", text: linkText },
      );
    }
    last = match.index + match[0].length;
  }
  if (last < source.length) {
    parts.push({ kind: "text", text: source.slice(last) });
  }
  return parts;
}
