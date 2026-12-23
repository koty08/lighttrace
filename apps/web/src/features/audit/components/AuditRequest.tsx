import { useQuery } from "@tanstack/react-query";
import { useId, useState } from "react";
import { useMe } from "../../auth";
import { useRemoveFromHistory } from "../api/mutations";
import { auditHistoryQueryOptions } from "../api/queries";
import { EXAMPLE_REPORT } from "../model/example";
import { displayUrl, formatDateTime } from "../model/format";
import { AuditUrlForm } from "./AuditUrlForm";
import { Chevron } from "../../../shared/ui/Chevron";
import { ExampleLedger } from "./ExampleLedger";
import { RecentAudits } from "./RecentAudits";

const INPUT_ID = "audit-request-url";

/**
 * 측정 요청 화면. 왼쪽에 주소 입력과 측정 방식, 오른쪽에 내 최근 측정(로그인했을 때)과 실제 측정의 예시 장부를 둔다
 */
export function AuditRequest({ initialUrl }: { initialUrl?: string }) {
  const me = useMe();
  return (
    <div className="grid gap-12 px-4 py-10 sm:px-8 lg:grid-cols-[380px_minmax(0,1fr)] lg:py-12">
      <section>
        <h1 className="text-2xl font-bold tracking-[-0.01em]">
          <label htmlFor={INPUT_ID}>측정할 주소</label>
        </h1>
        <AuditUrlForm variant="page" inputId={INPUT_ID} initialUrl={initialUrl} />
        <ul className="mt-3.5 text-[13px] leading-relaxed text-ink-muted">
          <li>접근성과 성능을 함께 재고, 성능은 3회 중 가운데 실행을 씁니다.</li>
          <li>보통 1~3분 걸리며, 결과는 리포트 화면에 채워집니다.</li>
          {!me && (
            <li>측정하려면 로그인이 필요합니다. 처음이면 계정이 만들어지고, 이름만 저장합니다.</li>
          )}
        </ul>
      </section>
      <Records />
    </div>
  );
}

/** 오른쪽 단. 로그인했으면 최근 측정이 위에 오고, 기록이 있으면 예시는 제목만 남기고 접는다 */
function Records() {
  const me = useMe();
  // 기록은 로그인했을 때만 조회한다. 로그아웃하면 이 부분이 빠지고 캐시도 지워진다(PER_USER_META)
  return me ? <MyRecords /> : <Example collapsed={false} />;
}

function MyRecords() {
  const history = useQuery(auditHistoryQueryOptions);
  const [removeError, setRemoveError] = useState<string | null>(null);
  const remove = useRemoveFromHistory({
    onFailure: (id, error) => {
      const audit = history.data?.find((item) => item.id === id);
      setRemoveError(
        `${audit ? `${displayUrl(audit.url)} ` : ""}기록을 지우지 못했습니다. ${error.message}`,
      );
    },
  });
  const audits = history.data;
  return (
    <div className="min-w-0 space-y-12">
      <RecentAudits
        audits={audits}
        isLoading={history.isFetching}
        onRetry={() => void history.refetch()}
        onRemove={(id) => {
          setRemoveError(null);
          remove.mutate(id);
        }}
        removeError={removeError}
      />
      <Example collapsed={audits !== undefined && audits.length > 0} />
    </div>
  );
}

const EXAMPLE_TITLE = "리포트는 통장처럼 읽습니다";

/** 실제 측정의 예시 장부. collapsed면 제목이 펼침 버튼이 된다 */
function Example({ collapsed }: { collapsed: boolean }) {
  const headingId = useId();
  const contentId = useId();
  const [open, setOpen] = useState(false);
  const visible = !collapsed || open;
  return (
    <section aria-labelledby={headingId}>
      <h2 id={headingId} className="text-base font-bold">
        {collapsed ? (
          <button
            type="button"
            aria-expanded={open}
            aria-controls={open ? contentId : undefined}
            onClick={() => setOpen(!open)}
            className="group flex items-baseline gap-2 text-left"
          >
            <Chevron open={open} />
            <span className="group-hover:underline">{EXAMPLE_TITLE}</span>
          </button>
        ) : (
          EXAMPLE_TITLE
        )}
      </h2>
      {visible && (
        <div id={contentId}>
          <p className="mt-1.5 max-w-[68ch] text-[13px] leading-relaxed text-ink-muted">
            100점에서 시작해 항목마다 감점을 빼고, 마지막 잔액이 점수입니다.
          </p>
          <p className="mt-4 flex flex-wrap items-baseline gap-x-2 text-xs text-ink-soft">
            <span className="rounded-[2px] border border-rule px-1.5 py-px font-semibold text-ink-muted">
              예시
            </span>
            {displayUrl(EXAMPLE_REPORT.url)} 접근성 · {formatDateTime(EXAMPLE_REPORT.measuredAt)}{" "}
            측정
          </p>
          <div className="mt-2">
            <ExampleLedger />
          </div>
        </div>
      )}
    </section>
  );
}
