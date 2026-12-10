import { useQuery } from "@tanstack/react-query";
import { useId, useState } from "react";
import { lighthouseAuditQueryOptions } from "../api/queries";
import type { LighthouseAudit } from "../api/queries";
import { parseExplanation } from "../model/explanation";
import { formatCell } from "../model/format";
import { InlineText } from "./InlineText";

const PAGE = 10;

/** 장부 행을 펼쳤을 때 보이는 audit 하나의 설명, 위반 요소, details 표 */
export function AuditDetail({
  auditId,
  lighthouseAuditId,
}: {
  auditId: string;
  lighthouseAuditId: string;
}) {
  const { data, error, isPending, refetch } = useQuery(
    lighthouseAuditQueryOptions(auditId, lighthouseAuditId),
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
  return <DetailBody audit={data} />;
}

function DetailBody({ audit }: { audit: LighthouseAudit }) {
  const empty = !audit.description && audit.nodes.length === 0 && audit.tables.length === 0;
  return (
    <div className="grid max-w-[72rem] gap-5">
      {audit.description && (
        <p className="max-w-[68ch] text-sm leading-relaxed text-ink">
          <InlineText text={audit.description} />
        </p>
      )}
      {audit.nodes.length > 0 && <Nodes nodes={audit.nodes} />}
      {audit.tables.map((table, index) => (
        <DetailTable key={index} table={table} />
      ))}
      {empty && <p className="text-sm text-ink-muted">Lighthouse가 남긴 세부 내역이 없습니다.</p>}
    </div>
  );
}

function Nodes({ nodes }: { nodes: LighthouseAudit["nodes"] }) {
  const [all, setAll] = useState(false);
  const headingId = useId();
  const shown = all ? nodes : nodes.slice(0, PAGE);
  return (
    <section>
      <h3 id={headingId} className="text-[13px] font-semibold text-ink-muted">
        위반 요소 {nodes.length}개
      </h3>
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
