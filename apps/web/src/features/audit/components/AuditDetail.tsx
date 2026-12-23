import { useQuery } from "@tanstack/react-query";
import { useId, useState } from "react";
import type { ReactNode } from "react";
import { lighthouseAuditQueryOptions } from "../api/queries";
import type { Audit, LighthouseAudit } from "../api/queries";
import { parseExplanation } from "../model/explanation";
import { formatCell, formatSavings } from "../model/format";
import { Chevron } from "../../../shared/ui/Chevron";
import { InlineText } from "../../../shared/ui/InlineText";
import { Remeasure } from "./Remeasure";

const PAGE = 10;

/** 접근성 audit의 요소는 고칠 대상(위반 요소)이고, 성능 audit의 요소는 관련된 요소(LCP 요소 등)다 */
type Kind = "accessibility" | "performance";

/** 펼친 행 안의 제목 단계. 원인 목록 안에서 다시 펼친 상세는 한 단계 아래다 */
type Level = 3 | 4;

/** 단계별 시간이 실제 로드에서 관측한 값이라 지표 값(느린 네트워크를 가정한 추정)과 다른 audit */
const OBSERVED_TIMINGS = new Set(["lcp-breakdown-insight"]);

/**
 * 장부 행을 펼쳤을 때 보이는 audit 하나의 설명, 요소, details 표.
 * 성능 지표면 그 지표에 영향을 준 audit 목록을 보여 주고, 목록의 항목을 펼치면 그 audit의 상세가 안에 열린다
 */
export function AuditDetail({
  audit,
  lighthouseAuditId,
  kind,
  level = 3,
}: {
  audit: Audit;
  lighthouseAuditId: string;
  kind: Kind;
  level?: Level;
}) {
  const { data, error, isPending, refetch } = useQuery(
    lighthouseAuditQueryOptions(audit.id, lighthouseAuditId),
  );

  if (isPending) {
    return <p className="text-sm text-ink-muted">세부 내역을 불러오는 중입니다…</p>;
  }
  if (error) {
    return (
      <p className="text-sm text-debit">
        세부 내역을 불러오지 못했습니다. {error.message}{" "}
        <button
          type="button"
          onClick={() => void refetch()}
          className="ml-1 font-semibold underline hover:no-underline"
        >
          다시 불러오기
        </button>
      </p>
    );
  }
  return <DetailBody audit={audit} detail={data} kind={kind} level={level} />;
}

function DetailBody({
  audit,
  detail,
  kind,
  level,
}: {
  audit: Audit;
  detail: LighthouseAudit;
  kind: Kind;
  level: Level;
}) {
  const empty =
    !detail.description &&
    detail.nodes.length === 0 &&
    detail.tables.length === 0 &&
    detail.contributors === null;
  return (
    <div className="grid max-w-[72rem] gap-5">
      {detail.description && (
        <p className="max-w-[68ch] text-sm leading-relaxed text-ink">
          <InlineText text={detail.description} />
        </p>
      )}
      {detail.contributors && (
        <Contributors audit={audit} contributors={detail.contributors} level={level} />
      )}
      {detail.nodes.length > 0 && (
        <Nodes nodes={detail.nodes} label={nodesLabel(detail.id, kind)} level={level} />
      )}
      {detail.tables.length > 0 && OBSERVED_TIMINGS.has(detail.id) && (
        <p className="-mb-3 max-w-[68ch] text-[13px] text-ink-muted">
          실제로 불러올 때 관측한 단계별 시간입니다. 지표 값은 느린 네트워크를 가정해 추정한 값이라
          합계가 다를 수 있습니다.
        </p>
      )}
      {detail.tables.map((table, index) => (
        <DetailTable key={index} table={table} />
      ))}
      {empty && <p className="text-sm text-ink-muted">Lighthouse가 남긴 세부 내역이 없습니다.</p>}
    </div>
  );
}

/** 요소 값이 LCP 요소 하나인 audit */
const LCP_ELEMENT_AUDITS = new Set(["lcp-breakdown-insight", "lcp-discovery-insight"]);

function nodesLabel(lighthouseAuditId: string, kind: Kind): string {
  if (LCP_ELEMENT_AUDITS.has(lighthouseAuditId)) {
    return "LCP 요소";
  }
  return kind === "accessibility" ? "위반 요소" : "관련 요소";
}

function Heading({ level, id, children }: { level: Level; id: string; children: ReactNode }) {
  const Tag = level === 3 ? "h3" : "h4";
  return (
    <Tag id={id} className="text-[13px] font-semibold text-ink-muted">
      {children}
    </Tag>
  );
}

/**
 * 성능 지표에 영향을 준 audit. 순서는 api가 정한다(줄일 수 있는 양이 큰 순).
 * 항목의 펼침은 화면 안의 상태다: URL의 open은 장부 행 하나만 가리킨다
 */
function Contributors({
  audit,
  contributors,
  level,
}: {
  audit: Audit;
  contributors: NonNullable<LighthouseAudit["contributors"]>;
  level: Level;
}) {
  const [openIds, setOpenIds] = useState<ReadonlySet<string>>(new Set());
  const headingId = useId();
  const { acronym, recorded, audits } = contributors;

  if (!recorded) {
    return (
      <div className="text-sm text-ink-muted">
        <p>
          이 측정에는 지표별 원인 정보가 없습니다. 원인 정보를 저장하기 전에 잰 측정이라, 다시
          측정하면 보입니다.
        </p>
        <Remeasure url={audit.url} />
      </div>
    );
  }
  if (audits.length === 0) {
    return (
      <p className="text-sm text-ink-muted">
        Lighthouse가 이 지표({acronym})에 연결한 개선 항목이 없습니다.
      </p>
    );
  }

  function toggle(id: string) {
    setOpenIds((previous) => {
      const next = new Set(previous);
      if (next.has(id)) {
        next.delete(id);
      } else {
        next.add(id);
      }
      return next;
    });
  }

  return (
    <section>
      <Heading level={level} id={headingId}>
        {acronym}에 영향을 준 항목 {audits.length}개
      </Heading>
      <p className="mt-1 max-w-[68ch] text-[13px] text-ink-muted">
        고치면 이 지표를 줄일 수 있는 양이 큰 순서입니다. 단축량이 없는 항목은 Lighthouse가 관련은
        있다고 봤지만 양을 추정하지 않은 것입니다.
      </p>
      <ol aria-labelledby={headingId} className="mt-2 border-t border-rule-soft">
        {audits.map((contributor) => {
          const expanded = openIds.has(contributor.id);
          const panelId = `${headingId}-${contributor.id}`;
          const savings = formatSavings(acronym, contributor.savings);
          return (
            <li key={contributor.id} className="border-b border-rule-soft">
              <button
                type="button"
                aria-expanded={expanded}
                aria-controls={expanded ? panelId : undefined}
                onClick={() => toggle(contributor.id)}
                className="group flex w-full items-baseline gap-2 py-2.5 text-left text-sm text-ink"
              >
                <Chevron open={expanded} />
                <span className="min-w-0 flex-1">
                  <span className="font-medium group-hover:underline">
                    <InlineText text={contributor.title ?? contributor.id} links={false} />
                  </span>
                  {/* displayValue는 audit 전체 기준이라 다른 지표의 절감량일 수 있다. 이 지표의 단축량이 있을 때만 곁들인다 */}
                  {savings && contributor.displayValue && (
                    <span className="mt-0.5 block text-xs text-ink-soft">
                      {contributor.displayValue}
                    </span>
                  )}
                </span>
                <span
                  className={`shrink-0 text-right text-[13px] whitespace-nowrap ${savings ? "font-semibold text-ink" : "text-ink-soft"}`}
                >
                  {savings ?? "단축량 추정 없음"}
                </span>
              </button>
              {expanded && (
                <div id={panelId} className="pb-5 pl-5">
                  <AuditDetail
                    audit={audit}
                    lighthouseAuditId={contributor.id}
                    kind="performance"
                    level={4}
                  />
                </div>
              )}
            </li>
          );
        })}
      </ol>
    </section>
  );
}

function Nodes({
  nodes,
  label,
  level,
}: {
  nodes: LighthouseAudit["nodes"];
  label: string;
  level: Level;
}) {
  const [all, setAll] = useState(false);
  const headingId = useId();
  const shown = all ? nodes : nodes.slice(0, PAGE);
  return (
    <section>
      <Heading level={level} id={headingId}>
        {label} {nodes.length}개
      </Heading>
      <ol aria-labelledby={headingId} className="mt-2 border-t border-rule-soft">
        {shown.map((node, index) => (
          <li key={index} className="grid gap-1.5 border-b border-rule-soft py-3 text-sm">
            <p className="flex gap-3">
              <span className="w-6 shrink-0 text-right text-ink-soft">{index + 1}</span>
              <code className="min-w-0 font-semibold break-all text-clause">
                {node.selector ?? node.nodeLabel ?? "선택자 없음"}
              </code>
            </p>
            {node.snippet && (
              <pre className="ml-9 overflow-x-auto rounded-[3px] border border-rule-soft bg-paper-raised px-3 py-2 text-[12.5px] leading-relaxed whitespace-pre-wrap break-all text-ink">
                {node.snippet}
              </pre>
            )}
            {node.explanation && <Explanation text={node.explanation} />}
          </li>
        ))}
      </ol>
      {nodes.length > PAGE && (
        <button
          type="button"
          onClick={() => setAll((value) => !value)}
          className="mt-2 text-sm font-semibold underline hover:no-underline"
        >
          {all ? "처음 10개만 보기" : `나머지 ${nodes.length - PAGE}개 더 보기`}
        </button>
      )}
    </section>
  );
}

function DetailTable({ table }: { table: LighthouseAudit["tables"][number] }) {
  const [all, setAll] = useState(false);
  const rows = all ? table.rows : table.rows.slice(0, PAGE);
  return (
    <div>
      <div className="overflow-x-auto">
        <table className="w-full border-collapse text-[13px]">
          <thead>
            <tr>
              {table.headings.map((heading, index) => (
                <th
                  key={index}
                  scope="col"
                  className={`border-b border-ink px-2 py-1.5 font-medium text-ink-muted ${isNumeric(heading.valueType) ? "text-right" : "text-left"}`}
                >
                  {heading.label ?? heading.key ?? ""}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((row, rowIndex) => (
              <tr key={rowIndex}>
                {row.map((cell, cellIndex) => {
                  const valueType = table.headings[cellIndex]?.valueType ?? null;
                  return (
                    <td
                      key={cellIndex}
                      className={`border-b border-rule-soft px-2 py-1.5 align-baseline ${isNumeric(cell.type ?? valueType) ? "text-right whitespace-nowrap" : "break-all"}`}
                    >
                      {formatCell(cell, valueType)}
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {table.rows.length > PAGE && (
        <button
          type="button"
          onClick={() => setAll((value) => !value)}
          className="mt-2 text-sm font-semibold underline hover:no-underline"
        >
          {all ? "처음 10행만 보기" : `나머지 ${table.rows.length - PAGE}행 더 보기`}
        </button>
      )}
    </div>
  );
}

function isNumeric(type: string | null): boolean {
  return type === "bytes" || type === "ms" || type === "timespanMs" || type === "numeric";
}

/** axe의 위반 설명. 묶음마다 머리말(한국어로 바꾼 것)과 고칠 조건 목록(영어 원문) */
function Explanation({ text }: { text: string }) {
  return (
    <div className="ml-9 grid gap-2 text-[13px] leading-relaxed text-ink-muted">
      {parseExplanation(text).map((group, index) => (
        <div key={index}>
          {group.heading && (
            <p lang={group.headingInEnglish ? "en" : undefined} className="font-semibold text-ink">
              {group.heading}
            </p>
          )}
          <ul lang="en" className="list-disc pl-5 marker:text-ink-soft">
            {group.items.map((item, itemIndex) => (
              <li key={itemIndex}>{item}</li>
            ))}
          </ul>
        </div>
      ))}
    </div>
  );
}
