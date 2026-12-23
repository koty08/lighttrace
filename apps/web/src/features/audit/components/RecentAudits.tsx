import { Link } from "@tanstack/react-router";
import { useCallback, useEffect, useId, useRef } from "react";
import type { AuditHistoryItem } from "../api/queries";
import { describeFailure } from "../model/failure";
import { displayUrl, formatDateTime } from "../model/format";
import { GRADE_COLOR, GRADE_LABEL, gradeOf } from "../model/grade";
import { toPoints } from "../model/ledger";
import { Folded, cell, foldMd, head, numeric } from "../../../shared/ui/ledger";

interface RecentAuditsProps {
  /** 최근 측정. 아직 받지 못했으면 undefined */
  audits: AuditHistoryItem[] | undefined;
  isLoading: boolean;
  onRetry: () => void;
  onRemove: (id: string) => void;
  /** 지우지 못한 줄과 이유. 다시 지우기를 누르면 사라진다 */
  removeError: string | null;
}

/**
 * 로그인한 사용자의 최근 측정 표. 줄마다 리포트 링크, 두 점수(장부의 잔액 열과 같은 규칙), 목록에서 지우기.
 * 목록을 받지 못하면 같은 제목 아래에서 다시 불러온다
 */
export function RecentAudits({
  audits,
  isLoading,
  onRetry,
  onRemove,
  removeError,
}: RecentAuditsProps) {
  const headingId = useId();
  const heading = useRef<HTMLHeadingElement>(null);
  const links = useRef(new Map<string, HTMLAnchorElement>());
  // 누른 버튼(지우기, 다시 불러오기)이 화면에서 사라지면 옮겨 갈 곳
  const focusNext = useRef<{ removedId: string | null; candidates: string[] } | null>(null);

  // 지우기는 서버가 받아들인 뒤에 줄이 빠진다. 그 사이 폴링으로 목록이 바뀔 수도 있어, 그 줄이 실제로 빠졌을 때 옮긴다
  useEffect(() => {
    const pending = focusNext.current;
    if (!pending || !audits || audits.some((audit) => audit.id === pending.removedId)) {
      return;
    }
    focusNext.current = null;
    // 기다리는 동안 다른 곳으로 옮겨 갔으면 그대로 둔다
    if (document.activeElement !== document.body) {
      return;
    }
    const next = pending.candidates.find((id) => links.current.has(id));
    (next ? links.current.get(next) : heading.current)?.focus();
  }, [audits]);

  const registerLink = useCallback((id: string, element: HTMLAnchorElement | null) => {
    if (element) {
      links.current.set(id, element);
    } else {
      links.current.delete(id);
    }
  }, []);

  function remove(index: number) {
    const ids = audits!.map((audit) => audit.id);
    // 다음 줄, 없으면 앞 줄, 그것도 없으면 제목
    focusNext.current = {
      removedId: ids[index]!,
      candidates: [...ids.slice(index + 1), ...ids.slice(0, index).reverse()],
    };
    onRemove(ids[index]!);
  }

  function retry() {
    focusNext.current = { removedId: null, candidates: [] };
    onRetry();
  }

  return (
    <section aria-labelledby={headingId}>
      <h2 id={headingId} ref={heading} tabIndex={-1} className="text-base font-bold">
        최근 측정{audits && ` ${audits.length}건`}
      </h2>
      {audits ? (
        <>
          <p className="mt-1.5 max-w-[68ch] text-[13px] leading-relaxed text-ink-muted">
            이 계정으로 요청한 측정을 최근 20건까지 보여 줍니다. 지우기는 이 목록에서만 빼며, 리포트
            링크는 계속 열립니다.
          </p>
          {removeError && (
            <p role="alert" className="mt-2 text-[13px] text-debit">
              {removeError}
            </p>
          )}
          <AuditTable audits={audits} registerLink={registerLink} onRemove={remove} />
        </>
      ) : (
        <>
          <p role="status" className="mt-1.5 text-[13px] leading-relaxed text-ink-muted">
            {isLoading
              ? "기록을 불러오는 중…"
              : "기록을 불러오지 못했습니다. 측정 요청은 할 수 있습니다."}
          </p>
          <button
            type="button"
            aria-disabled={isLoading}
            onClick={isLoading ? undefined : retry}
            className="mt-3 h-[34px] rounded-[4px] border border-ink px-3.5 text-sm text-ink hover:bg-ink hover:text-paper aria-disabled:opacity-60"
          >
            다시 불러오기
          </button>
        </>
      )}
    </section>
  );
}

function AuditTable({
  audits,
  registerLink,
  onRemove,
}: {
  audits: AuditHistoryItem[];
  registerLink: (id: string, element: HTMLAnchorElement | null) => void;
  onRemove: (index: number) => void;
}) {
  return (
    <table className="mt-3 w-full table-fixed border-collapse text-sm">
      <caption className="sr-only">최근 측정. 주소를 누르면 그 리포트가 열립니다.</caption>
      <thead>
        <tr>
          <th scope="col" className={head}>
            주소
          </th>
          <th scope="col" className={`${head} w-52 ${foldMd}`}>
            <Folded below="md">요청 시각</Folded>
          </th>
          <th scope="col" className={`${head} ${numeric} w-[4.25rem] sm:w-28`}>
            접근성
          </th>
          <th scope="col" className={`${head} ${numeric} w-[4.25rem] sm:w-28`}>
            성능
          </th>
          <th scope="col" className={`${head} w-13 sm:w-20`}>
            <span className="sr-only">지우기</span>
          </th>
        </tr>
      </thead>
      <tbody>
        {audits.length === 0 && (
          <tr>
            <td colSpan={5} className={`${cell} text-ink-muted`}>
              기록에 남은 측정이 없습니다. 측정하면 여기에 기록됩니다.
            </td>
          </tr>
        )}
        {audits.map((audit, index) => (
          <tr key={audit.id}>
            <td className={cell}>
              <Link
                ref={(element) => registerLink(audit.id, element)}
                to="/audits/$auditId"
                params={{ auditId: audit.id }}
                title={audit.url}
                className="font-medium wrap-anywhere text-ink underline-offset-2 hover:underline"
              >
                {displayUrl(audit.url, 60)}
              </Link>
              {/* 좁은 화면에서 접힌 요청 시각을 보이게 옮긴 줄. 화면 읽기 프로그램은 접힌 칸에서 읽는다 */}
              <span aria-hidden="true" className="mt-0.5 block text-xs text-ink-soft md:hidden">
                {formatDateTime(audit.requestedAt)}
              </span>
              {audit.status === "FAILED" && (
                <span className="mt-0.5 block text-xs text-ink-soft">
                  {describeFailure(audit.errorCode ?? "")}
                </span>
              )}
            </td>
            <td className={`${cell} whitespace-nowrap text-ink-soft ${foldMd}`}>
              <Folded below="md">{formatDateTime(audit.requestedAt)}</Folded>
            </td>
            <ResultCells audit={audit} />
            <td className={`${cell} text-right`}>
              <button
                type="button"
                onClick={() => onRemove(index)}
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
  );
}

function ResultCells({ audit }: { audit: AuditHistoryItem }) {
  if (audit.status === "COMPLETED") {
    return (
      <>
        <ScoreCell score={audit.accessibilityScore} />
        <ScoreCell score={audit.performanceScore} />
      </>
    );
  }
  if (audit.status === "FAILED") {
    return (
      <td colSpan={2} className={`${cell} text-right text-xs font-semibold text-debit`}>
        측정 실패
      </td>
    );
  }
  return (
    <td colSpan={2} className={`${cell} text-right text-ink-muted`}>
      측정 중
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
