import { Link } from "@tanstack/react-router";
import { KWCAG_TAB, requestItemFocus } from "../model/kwcag";
import type { KwcagLink } from "../model/kwcag";

/**
 * 장부 행의 KWCAG 검사항목 번호. 번호를 누르면 그 검사항목을 펼친 검사항목 탭으로 간다.
 * auditId가 없으면(측정 요청 화면의 예시 장부) 링크 없이 번호만 적는다.
 * 이은 검사항목이 없으면 그 사유를 옅은 글자로 적는다
 */
export function ItemLinks({
  auditId,
  link,
  names,
  roomy = false,
}: {
  auditId: string | null;
  link: KwcagLink | null;
  names: ReadonlyMap<string, string>;
  /**
   * 작은 글자 줄(좁은 화면의 적요 아래 줄)에 둘 때. 링크를 24px 높이로 키워 누르기 쉽게 한다(WCAG 2.5.8).
   * 장부 칸에서는 줄 간격이 넉넉해 키우지 않는다
   */
  roomy?: boolean;
}) {
  if (link === null) {
    return null;
  }
  if (link.items.length === 0) {
    return (
      <span className="text-ink-soft">
        {link.unmappedReason === "NOT_IN_MAPPING" ? "매핑에 없음" : "대응 항목 없음"}
      </span>
    );
  }
  return (
    <span className="inline-flex flex-wrap gap-x-2.5">
      {link.items.map((item) => (
        <span key={item.id} className="whitespace-nowrap">
          {auditId === null ? (
            <span className="font-medium text-clause tabular-nums">{item.id}</span>
          ) : (
            <Link
              to="/audits/$auditId"
              params={{ auditId }}
              search={{ category: KWCAG_TAB, open: item.id }}
              // 검사항목 탭이 펼친 항목으로 포커스를 옮기며 그 자리로 스크롤한다
              resetScroll={false}
              onClick={() => requestItemFocus(item.id)}
              className={`font-medium text-clause tabular-nums underline-offset-2 hover:underline ${roomy ? "inline-block min-h-6 leading-6" : ""}`}
            >
              {item.id}
              {names.has(item.id) && <span className="sr-only"> ({names.get(item.id)})</span>}
            </Link>
          )}
          {item.relation === "RELATED" && <span className="ml-1 text-ink-soft">참고</span>}
        </span>
      ))}
    </span>
  );
}
