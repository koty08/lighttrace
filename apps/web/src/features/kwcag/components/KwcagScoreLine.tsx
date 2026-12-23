import { Link } from "@tanstack/react-router";
import { Fragment } from "react";
import { KWCAG_TAB, allItems, automatedItemCount, statusCounts } from "../model/kwcag";
import type { Kwcag } from "../model/kwcag";

/**
 * 점수 칸의 접근성 점수 아래 두 줄: 검사항목 결과(검사항목 탭으로 가는 링크)와 자동 검사의 한계.
 * 점수가 높아도 자동 검사가 닿지 않는 검사항목이 많다는 것을 점수 바로 옆에서 알린다
 */
export function KwcagScoreLine({ auditId, kwcag }: { auditId: string; kwcag: Kwcag }) {
  const counts = statusCounts(kwcag);
  return (
    <>
      <p className="mt-1.5 text-[13px]">
        <Link
          to="/audits/$auditId"
          params={{ auditId }}
          search={(prev) => ({ ...prev, category: KWCAG_TAB, open: undefined })}
          resetScroll={false}
          className="text-clause underline underline-offset-2 hover:no-underline"
        >
          {/* 구절마다 줄바꿈 없이 묶어 좁은 칸에서도 " · "에서만 줄이 바뀐다.
              판정 못 함은 위반이 0이어도 문제가 없는 것처럼 보이지 않게 함께 적는다 */}
          {segments(counts).map((segment, index, all) => (
            <Fragment key={segment}>
              <span className="whitespace-nowrap">
                {segment}
                {index < all.length - 1 && " ·"}
              </span>
              {index < all.length - 1 && " "}
            </Fragment>
          ))}
        </Link>
      </p>
      <p className="mt-0.5 text-xs leading-relaxed text-ink-soft">
        자동 검사는 {allItems(kwcag).length}개 검사항목 중 {automatedItemCount(kwcag)}개만 일부
        확인합니다
      </p>
    </>
  );
}

function segments(counts: ReturnType<typeof statusCounts>): string[] {
  return [
    `KWCAG 위반 ${counts.VIOLATION}개 항목`,
    ...(counts.ERROR > 0 ? [`판정 못 함 ${counts.ERROR}개`] : []),
    ...(counts.REVIEW > 0 ? [`확인 권장 ${counts.REVIEW}개`] : []),
  ];
}
