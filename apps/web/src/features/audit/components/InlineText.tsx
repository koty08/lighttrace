import type { ReactNode } from "react";
import { parseInline } from "../model/inline";
import type { InlinePart } from "../model/inline";

/** 이 길이 이하의 코드 조각은 줄바꿈하지 않는다. 긴 것만 줄바꿈을 허용한다 */
const NOWRAP_CODE_LENGTH = 24;

/** 코드 조각 바로 뒤에 붙은 글자(조사 "이(가)", "을(를)" 등). 공백 전까지 */
const ATTACHED = /^[^\s]+/;

/**
 * Lighthouse 문구를 그린다. 코드 조각은 code, 링크는 a로.
 * 버튼 안처럼 링크를 넣을 수 없는 자리에서는 links={false}로 링크 글자만 남긴다
 */
export function InlineText({ text, links = true }: { text: string; links?: boolean }) {
  const parts = parseInline(text);
  const nodes: ReactNode[] = [];
  for (let index = 0; index < parts.length; index++) {
    const part = parts[index]!;
    if (part.kind === "code" && part.text.length <= NOWRAP_CODE_LENGTH) {
      // 짧은 코드 조각은 가운데서 끊기지 않게("[maximum-" / "scale]") 한 덩어리로 두고,
      // 뒤에 붙은 조사도 함께 묶어 조사만 다음 줄로 떨어지지 않게 한다
      const next = parts[index + 1];
      const attached = next?.kind === "text" ? (ATTACHED.exec(next.text)?.[0] ?? "") : "";
      nodes.push(
        <span key={index} className="whitespace-nowrap">
          <Code text={part.text} />
          {attached}
        </span>,
      );
      if (attached && next?.kind === "text") {
        parts[index + 1] = { kind: "text", text: next.text.slice(attached.length) };
      }
      continue;
    }
    nodes.push(renderPart(part, index, links));
  }
  return <>{nodes}</>;
}

function renderPart(part: InlinePart, index: number, links: boolean): ReactNode {
  if (part.kind === "code") {
    return <Code key={index} text={part.text} />;
  }
  if (part.kind === "link" && links) {
    return (
      <a key={index} href={part.href} className="text-clause underline hover:no-underline">
        {part.text}
      </a>
    );
  }
  return part.text;
}

function Code({ text }: { text: string }) {
  return <code className="rounded-[2px] bg-ink/[0.07] px-1 text-[0.88em]">{text}</code>;
}
