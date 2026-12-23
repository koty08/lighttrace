import type { ReactNode } from "react";
import { KwcagScoreLine } from "../../kwcag";
import type { Audit } from "../api/queries";
import { categoryName } from "../model/format";
import { GRADE_COLOR, GRADE_LABEL, gradeOf } from "../model/grade";
import { toPoints } from "../model/ledger";

/** 왼쪽 칸: 카테고리별 점수를 잔액처럼. 점수가 크게 보이는 곳은 여기 한 곳이다 */
export function ScorePanel({ audit }: { audit: Audit }) {
  return (
    <section
      aria-labelledby="scores-heading"
      className="border-b border-rule px-4 py-3 sm:px-8 sm:py-5 lg:border-r lg:border-b-0 lg:py-6"
    >
      <h2 id="scores-heading" className="sr-only">
        카테고리별 점수
      </h2>
      {audit.status === "COMPLETED" && audit.categories.length > 0 ? (
        <>
          <ul className="grid grid-cols-2 gap-x-6 lg:grid-cols-1">
            {audit.categories.map((category) => (
              <li key={category.id} className="border-rule lg:border-b lg:py-4 lg:first:pt-0">
                <Account
                  name={categoryName(category.id, category.title)}
                  points={toPoints(category.score)}
                  detail={`감점 ${category.deductions.length}건 · 통과 ${category.passedCount}개`}
                >
                  {category.id === "accessibility" && audit.kwcag && (
                    <KwcagScoreLine auditId={audit.id} kwcag={audit.kwcag} />
                  )}
                </Account>
              </li>
            ))}
          </ul>
          <p className="mt-4 hidden max-w-[34ch] text-xs leading-relaxed text-ink-muted lg:block">
            감점은 항목의 Lighthouse 가중치와 미달 정도로 계산합니다. 100점에서 감점을 모두 빼면
            점수입니다.
          </p>
        </>
      ) : (
        <p className="text-sm text-ink-muted">
          {audit.status === "PENDING"
            ? "측정이 끝나면 카테고리별 점수가 여기에 나옵니다."
            : audit.status === "FAILED"
              ? "측정에 실패해 점수가 없습니다."
              : "리포트 내용이 없어 점수를 보여 줄 수 없습니다."}
        </p>
      )}
    </section>
  );
}

function Account({
  name,
  points,
  detail,
  children,
}: {
  name: string;
  points: number | null;
  detail: string;
  /** 점수 아래 덧붙이는 줄 (접근성의 KWCAG 결과) */
  children?: ReactNode;
}) {
  const grade = points === null ? null : gradeOf(points);
  return (
    <>
      <p className="flex justify-between text-[13px] text-ink-muted">
        <span>{name}</span>
        {grade && <span className={`font-bold ${GRADE_COLOR[grade]}`}>{GRADE_LABEL[grade]}</span>}
      </p>
      {points === null ? (
        <p className="mt-1 text-2xl leading-[1.6] font-bold">점수 없음</p>
      ) : (
        <p className="text-[40px] leading-[1.1] font-extrabold tracking-[-0.03em] sm:text-[44px] lg:text-[56px]">
          {points}
          <span
            aria-hidden="true"
            className="ml-1 text-xl font-medium tracking-normal text-ink-muted"
          >
            /100
          </span>
          <span className="sr-only">점</span>
        </p>
      )}
      <p className="text-[13px] text-ink-soft">{detail}</p>
      {children}
    </>
  );
}
