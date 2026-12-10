import { useEffect } from "react";
import type { Audit } from "../api/queries";
import { categoryName, displayUrl } from "../model/format";
import { toPoints } from "../model/ledger";
import type { ReportSearch } from "../model/search";
import { LedgerSection } from "./Ledger";
import { ReportHeader } from "./ReportHeader";
import { ScorePanel } from "./ScorePanel";

/** 결과 리포트 한 화면: 헤더, 왼쪽 점수 칸, 오른쪽 감점 장부 */
export function AuditReport({ audit, search }: { audit: Audit; search: ReportSearch }) {
  const category =
    audit.categories.find((candidate) => candidate.id === search.category) ?? audit.categories[0];

  // 리포트를 떠나면 원래 제목(index.html의 "LightTrace")으로 되돌린다
  useEffect(() => {
    const previous = document.title;
    document.title = `${displayUrl(audit.url, 40)} 측정 리포트 · LightTrace`;
    return () => {
      document.title = previous;
    };
  }, [audit.url]);

  // 넓은 화면에서는 점수 칸과 장부 사이 세로 괘선이 화면 아래까지 이어지게 본문 높이를 채운다 (상단 바 3.5rem 제외)
  return (
    <div className="flex flex-col lg:min-h-[calc(100dvh-3.5rem)]">
      <ReportHeader audit={audit} />
      <p role="status" className="sr-only">
        {statusMessage(audit)}
      </p>
      <div className="grid flex-1 lg:grid-cols-[300px_minmax(0,1fr)]">
        <ScorePanel audit={audit} />
        <LedgerSection audit={audit} category={category} search={search} />
      </div>
    </div>
  );
}

/** 폴링하다 상태가 바뀌면 화면 읽기 프로그램에 알린다 */
function statusMessage(audit: Audit): string {
  if (audit.status === "PENDING") {
    return "측정 중입니다.";
  }
  if (audit.status === "FAILED") {
    return "측정에 실패했습니다.";
  }
  if (audit.categories.length === 0) {
    return "측정이 끝났지만 리포트 내용이 없습니다.";
  }
  const scores = audit.categories
    .map((category) => {
      const points = toPoints(category.score);
      return `${categoryName(category.id, category.title)} ${points === null ? "점수 없음" : `${points}점`}`;
    })
    .join(", ");
  return `측정이 끝났습니다. ${scores}.`;
}
