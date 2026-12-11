import { Link } from "@tanstack/react-router";
import { useEffect, useId, useRef } from "react";
import { describeFailure } from "../model/failure";
import { displayUrl, formatDateTime } from "../model/format";
import { GRADE_COLOR, GRADE_LABEL, gradeOf } from "../model/grade";
import { toPoints } from "../model/ledger";
import type { RecentAudit } from "../model/recent";
import { Folded, cell, foldMd, head, numeric } from "./ledgerParts";

/**
 * 최근 측정 표. 줄마다 리포트 링크, 두 점수(장부의 잔액 열과 같은 규칙), 목록에서 지우기.
 * 지금은 기록을 저장하지 않아 어느 화면에도 띄우지 않는다 (계정·DB와 함께 붙인다)
 */
export function RecentAudits({
  audits,
  onRemove,
}: {
  audits: RecentAudit[];
  onRemove: (id: string) => void;
}) {
  const headingId = useId();
  const heading = useRef<HTMLHeadingElement>(null);
  const links = useRef(new Map<string, HTMLAnchorElement>());
  // 지운 줄의 다음 줄(없으면 앞 줄, 그것도 없으면 제목)로 포커스를 옮긴다. 목록은 부모가 바꾸므로 바뀐 뒤에 옮긴다
  const focusAfterRemove = useRef<string | null | undefined>(undefined);

  useEffect(() => {
    const pending = focusAfterRemove.current;
    if (pending === undefined) {
      return;
    }
    focusAfterRemove.current = undefined;
    const target = pending === null ? undefined : links.current.get(pending);
    (target ?? heading.current)?.focus();
  }, [audits]);

  function remove(index: number) {
    const next = audits[index + 1] ?? audits[index - 1];
    focusAfterRemove.current = next ? next.id : null;
    onRemove(audits[index]!.id);
  }

  return (
    <section aria-labelledby={headingId}>
      <h2 id={headingId} ref={heading} tabIndex={-1} className="text-base font-bold">
        최근 측정 {audits.length}건
      </h2>
      <table className="mt-3 w-full table-fixed border-collapse text-sm">
        <caption className="sr-only">최근 측정. 주소를 누르면 그 리포트가 열립니다.</caption>
        <thead>
          <tr>
            <th scope="col" className={head}>
              주소
            </th>
            <th scope="col" className={`${head} w-44 ${foldMd}`}>
              <Folded below="md">요청 시각</Folded>
            </th>
            <th scope="col" className={`${head} ${numeric} w-24 sm:w-28`}>
              접근성
            </th>
            <th scope="col" className={`${head} ${numeric} w-24 sm:w-28`}>
              성능
            </th>
            <th scope="col" className={`${head} w-16 sm:w-20`}>
              <span className="sr-only">지우기</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {audits.length === 0 && (
            <tr>
              <td colSpan={5} className={`${cell} text-ink-muted`}>
                아직 요청한 측정이 없습니다.
              </td>
            </tr>
          )}
          {audits.map((audit, index) => (
            <tr key={audit.id}>
              <td className={cell}>
                <Link
                  ref={(element) => {
                    if (element) {
                      links.current.set(audit.id, element);
                    } else {
                      links.current.delete(audit.id);
                    }
                  }}
                  to="/audits/$auditId"
                  params={{ auditId: audit.id }}
                  title={audit.url}
                  className="font-medium break-all text-ink underline-offset-2 hover:underline"
                >
                  {displayUrl(audit.url, 60)}
                </Link>
                {/* 좁은 화면에서 접힌 요청 시각을 보이게 옮긴 줄. 화면 읽기 프로그램은 접힌 칸에서 읽는다 */}
                <span aria-hidden="true" className="mt-0.5 block text-xs text-ink-soft md:hidden">
                  {formatDateTime(audit.requestedAt)}
                </span>
              </td>
              <td className={`${cell} text-ink-soft ${foldMd}`}>
                <Folded below="md">{formatDateTime(audit.requestedAt)}</Folded>
              </td>
              <ResultCells result={audit.result} />
              <td className={`${cell} text-right`}>
                <button
                  type="button"
                  onClick={() => remove(index)}
                  // 같은 주소를 여러 번 잴 수 있으므로 요청 시각까지 넣어 버튼을 구분한다
                  aria-label={`${displayUrl(audit.url, 60)} ${formatDateTime(audit.requestedAt)} 측정 기록 지우기`}
                  className="text-xs text-ink-muted underline underline-offset-2 hover:no-underline"
                >
                  지우기
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  );
}

function ResultCells({ result }: { result: RecentAudit["result"] }) {
  if (result.status === "COMPLETED") {
    return (
      <>
        <ScoreCell score={result.accessibility} />
        <ScoreCell score={result.performance} />
      </>
    );
  }
  if (result.status === "FAILED") {
    return (
      <td colSpan={2} className={`${cell} text-right`}>
        <span className="text-xs font-semibold text-debit">측정 실패</span>
        <span className="mt-0.5 block text-xs text-ink-soft">
          {describeFailure(result.errorCode ?? "")}
        </span>
      </td>
    );
  }
  return (
    <td colSpan={2} className={`${cell} text-right text-ink-soft`}>
      결과 확인 전
    </td>
  );
}

/** 점수와 등급 글자. 등급 색 옆에는 늘 등급 글자를 둔다 */
function ScoreCell({ score }: { score: number | null }) {
  const points = toPoints(score);
  if (points === null) {
    return <td className={`${cell} ${numeric} text-xs text-ink-soft`}>점수 없음</td>;
  }
  const grade = gradeOf(points);
  return (
    <td className={`${cell} ${numeric}`}>
      <span className="font-bold">{points}</span>{" "}
      <span className={`text-xs font-semibold ${GRADE_COLOR[grade]}`}>{GRADE_LABEL[grade]}</span>
    </td>
  );
}
