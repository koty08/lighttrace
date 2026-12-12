import { useMe } from "../../auth";
import { EXAMPLE_REPORT } from "../model/example";
import { displayUrl, formatDateTime } from "../model/format";
import { AuditUrlForm } from "./AuditUrlForm";
import { ExampleLedger } from "./ExampleLedger";

const INPUT_ID = "audit-request-url";

/**
 * 측정 요청 화면. 왼쪽에 주소 입력과 측정 방식, 오른쪽에 실제 측정의 예시 장부를 둔다.
 * 최근 측정 표(RecentAudits)는 기록을 저장하게 되면(계정·DB) 오른쪽 단에 들어온다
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
      <section aria-labelledby="example-heading" className="min-w-0">
        <h2 id="example-heading" className="text-base font-bold">
          리포트는 통장처럼 읽습니다
        </h2>
        <p className="mt-1.5 max-w-[68ch] text-[13px] leading-relaxed text-ink-muted">
          100점에서 시작해 항목마다 감점을 빼고, 마지막 잔액이 점수입니다.
        </p>
        <p className="mt-4 flex flex-wrap items-baseline gap-x-2 text-xs text-ink-soft">
          <span className="rounded-[2px] border border-rule px-1.5 py-px font-semibold text-ink-muted">
            예시
          </span>
          {displayUrl(EXAMPLE_REPORT.url)} 접근성 · {formatDateTime(EXAMPLE_REPORT.measuredAt)} 측정
        </p>
        <div className="mt-2">
          <ExampleLedger />
        </div>
      </section>
    </div>
  );
}
