import { useState } from "react";
import type { Audit } from "../api/queries";
import { displayUrl, formatDateTime, runDescription } from "../model/format";
import { CopyLinkButton } from "./CopyLinkButton";

/** 어느 주소를 언제 어떻게 쟀는지. 공유 링크로 처음 들어온 사람도 여기서 측정 조건을 안다 */
export function ReportHeader({ audit }: { audit: Audit }) {
  const [fullUrl, setFullUrl] = useState(false);
  const shown = displayUrl(audit.url);
  const truncated = shown.includes("…");

  return (
    <div className="flex items-start gap-x-6 gap-y-3 border-b border-rule px-4 pt-4 pb-3 sm:items-end sm:px-8 sm:pt-6 sm:pb-4">
      <div className="min-w-0 flex-1">
        <h1 className="text-xl font-bold tracking-[-0.01em] text-balance break-all sm:text-2xl">
          <span aria-hidden="true">{shown}</span>
          <span className="sr-only">{audit.url} 측정 리포트</span>
        </h1>
        {truncated && (
          <>
            <button
              type="button"
              aria-expanded={fullUrl}
              aria-controls="full-url"
              onClick={() => setFullUrl((value) => !value)}
              className="mt-1 text-[13px] text-ink-muted underline hover:no-underline"
            >
              {fullUrl ? "전체 주소 접기" : "전체 주소 보기"}
            </button>
            {fullUrl && (
              <p id="full-url" className="mt-1 font-mono text-[13px] break-all text-ink">
                {audit.url}
              </p>
            )}
          </>
        )}
        <p className="mt-1 text-[13px] text-ink-muted">
          <Meta audit={audit} />
        </p>
      </div>
      <CopyLinkButton />
    </div>
  );
}

function Meta({ audit }: { audit: Audit }) {
  if (audit.status === "PENDING") {
    return (
      <>
        <time dateTime={audit.requestedAt}>{formatDateTime(audit.requestedAt)}</time> 요청 · 측정 중
      </>
    );
  }
  const at = audit.measuredAt ?? audit.requestedAt;
  if (audit.status === "FAILED") {
    return (
      <>
        <time dateTime={at}>{formatDateTime(at)}</time> 측정 실패
      </>
    );
  }
  return (
    <>
      <time dateTime={at}>{formatDateTime(at)}</time> 측정
      {audit.categories.length > 0 && (
        <> · {runDescription(audit.categories.map((category) => category.id))}</>
      )}
      {audit.lighthouseVersion && <> · Lighthouse {audit.lighthouseVersion}</>}
    </>
  );
}
