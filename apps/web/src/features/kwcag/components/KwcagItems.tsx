import { useNavigate } from "@tanstack/react-router";
import { Fragment, useEffect, useId, useRef, useState } from "react";
import type { ReactNode } from "react";
import { Chevron } from "../../../shared/ui/Chevron";
import { InlineText } from "../../../shared/ui/InlineText";
import { Folded, cell, foldSm, head, numeric } from "../../../shared/ui/ledger";
import {
  OUTCOME_LABEL,
  STATUS_LABEL,
  automatedItemCount,
  allItems,
  foundNodes,
  formatFoundNodes,
  majorOf,
  notableUnmapped,
  statusCounts,
  takeItemFocus,
} from "../model/kwcag";
import type { ItemStatus, Kwcag, KwcagItem, KwcagLinkedAudit, Outcome } from "../model/kwcag";

/** 펼친 audit의 상세(설명, 위반 요소). audit 기능의 상세 조회를 그대로 쓰도록 리포트가 넘겨준다 */
export type RenderAuditDetail = (lighthouseAuditId: string) => ReactNode;

const COLUMNS = 4;

/**
 * 검사항목 표의 틀. 측정 중·실패에도 완료 화면과 같은 열로 그린다(격자는 그대로).
 * 열은 번호 · 검사항목 · 상태 · 발견 요소이고, 좁은 화면에서는 발견 요소 열을 접는다
 */
export function KwcagTable({ caption, children }: { caption: string; children: ReactNode }) {
  return (
    <table className="w-full table-fixed border-collapse text-sm">
      <caption className="sr-only">{caption}</caption>
      <thead>
        <tr>
          <th scope="col" className={`${head} w-14 whitespace-nowrap sm:w-20`}>
            번호
          </th>
          <th scope="col" className={head}>
            검사항목
          </th>
          <th scope="col" className={`${head} w-[7.5rem] sm:w-32`}>
            상태
          </th>
          <th scope="col" className={`${head} ${numeric} w-20 ${foldSm}`}>
            <Folded below="sm">발견 요소</Folded>
          </th>
        </tr>
      </thead>
      {children}
    </table>
  );
}

/** KWCAG 검사항목 탭: 상태 요약, 판 정보, 검사항목 33개, 이은 검사항목이 없는 audit */
export function KwcagItems({
  auditId,
  kwcag,
  lighthouseVersion,
  openId,
  renderAuditDetail,
}: {
  auditId: string;
  kwcag: Kwcag;
  /** 측정의 Lighthouse 버전. 매핑과 메이저가 다를 때 알리는 데 쓴다 */
  lighthouseVersion: string | null;
  openId: string | undefined;
  renderAuditDetail: RenderAuditDetail;
}) {
  const navigate = useNavigate();
  const buttons = useRef(new Map<string, HTMLButtonElement>());
  const total = allItems(kwcag).length;

  function open(id: string | undefined) {
    void navigate({
      to: "/audits/$auditId",
      params: { auditId },
      search: (prev) => ({ ...prev, open: id }),
      replace: true,
      resetScroll: false,
    });
  }

  // 장부의 검사항목 번호를 눌러 왔으면 누른 링크가 사라져 포커스가 문서로 돌아간다.
  // 그때만 펼친 검사항목의 버튼으로 포커스를 옮겨(보이는 곳까지 스크롤) 이어서 읽게 한다.
  // 공유 링크를 처음 열 때는 옮기지 않아 건너뛰기 링크부터 읽을 수 있다
  const initialOpenId = useRef(openId);
  useEffect(() => {
    const id = initialOpenId.current;
    if (takeItemFocus(id) && id !== undefined) {
      buttons.current.get(id)?.focus();
    }
  }, []);

  return (
    <>
      <Overview kwcag={kwcag} total={total} lighthouseVersion={lighthouseVersion} />
      <KwcagTable
        caption={`KWCAG 검사항목 ${total}개. 원칙과 지침 순서이고, 상태는 자동 검사로 확인한 범위의 결과입니다.`}
      >
        {kwcag.principles.map((principle) => (
          <tbody key={principle.id}>
            <tr>
              <th
                scope="rowgroup"
                colSpan={COLUMNS}
                className="border-b border-rule px-2 pt-6 pb-2 text-left text-[13px] font-bold text-ink sm:px-3"
              >
                {principle.id}. {principle.name}
              </th>
            </tr>
            {principle.guidelines.map((guideline) => (
              <GuidelineRows key={guideline.id} id={guideline.id} name={guideline.name}>
                {guideline.items.map((item) => (
                  <ItemRows
                    key={item.id}
                    item={item}
                    expanded={item.id === openId}
                    onToggle={() => open(item.id === openId ? undefined : item.id)}
                    renderAuditDetail={renderAuditDetail}
                    buttonRef={(element) => {
                      if (element) {
                        buttons.current.set(item.id, element);
                      } else {
                        buttons.current.delete(item.id);
                      }
                    }}
                  />
                ))}
              </GuidelineRows>
            ))}
          </tbody>
        ))}
      </KwcagTable>
      <Unmapped kwcag={kwcag} renderAuditDetail={renderAuditDetail} />
    </>
  );
}

const SUMMARY_ORDER: ItemStatus[] = [
  "VIOLATION",
  "REVIEW",
  "ERROR",
  "NO_ISSUE_FOUND",
  "NOT_APPLICABLE",
  "NOT_CHECKED",
];

function Overview({
  kwcag,
  total,
  lighthouseVersion,
}: {
  kwcag: Kwcag;
  total: number;
  lighthouseVersion: string | null;
}) {
  const counts = statusCounts(kwcag);
  // 위반은 0이어도 적는다. 나머지는 있는 상태만
  const shown = SUMMARY_ORDER.filter((status) => status === "VIOLATION" || counts[status] > 0);
  const { standard, mapping } = kwcag;
  return (
    <div className="grid gap-1.5 pt-4 pb-2">
      <p className="text-sm text-ink">
        {/* 구분자는 앞 구절 끝에 붙여, 줄이 바뀌면 가운뎃점이 줄 끝에 남고 다음 줄이 구절로 시작한다 */}
        {shown.map((status, index) => (
          <Fragment key={status}>
            <span className="whitespace-nowrap">
              {STATUS_LABEL[status]}{" "}
              <span className="font-bold tabular-nums">{counts[status]}</span>
              {index < shown.length - 1 && <span className="text-ink-soft"> ·</span>}
            </span>
            {index < shown.length - 1 && " "}
          </Fragment>
        ))}
      </p>
      <p className="max-w-[68ch] text-xs leading-relaxed text-ink-soft">
        자동 검사는 {total}개 검사항목 중 {automatedItemCount(kwcag)}개를 일부만 확인합니다.
        &ldquo;발견 없음&rdquo;은 자동 검사가 위반을 찾지 못했다는 뜻이고, 그 검사항목을 지켰다는
        뜻은 아닙니다.
      </p>
      <p className="text-xs text-ink-soft">
        {standard.name}({standard.id}, {standard.revisedAt} 개정) · 매핑 {mapping.revision} 판,
        Lighthouse {mapping.lighthouse}, axe-core {mapping.axeCore}에서 확인
      </p>
      {!kwcag.lighthouseMajorMatches && (
        <p className="max-w-[68ch] text-[13px] leading-relaxed text-ink">
          이 측정은 Lighthouse {lighthouseVersion ?? "(버전 모름)"}로 쟀고, 매핑은 Lighthouse{" "}
          {majorOf(mapping.lighthouse)} 기준입니다. 바뀐 audit은 검사항목 결과에 들어가지 않았을 수
          있습니다.
        </p>
      )}
    </div>
  );
}

function GuidelineRows({ id, name, children }: { id: string; name: string; children: ReactNode }) {
  return (
    <>
      <tr>
        <td
          colSpan={COLUMNS}
          className="border-b border-rule-soft px-2 pt-3 pb-1.5 text-xs text-ink-muted sm:px-3"
        >
          {id} {name}
        </td>
      </tr>
      {children}
    </>
  );
}

const STATUS_STYLE: Record<ItemStatus, string> = {
  VIOLATION: "font-bold text-ink",
  REVIEW: "font-semibold text-ink",
  ERROR: "font-semibold text-ink",
  NO_ISSUE_FOUND: "text-ink-muted",
  NOT_APPLICABLE: "text-ink-muted",
  NOT_CHECKED: "text-ink-soft",
};

function ItemRows({
  item,
  expanded,
  onToggle,
  renderAuditDetail,
  buttonRef,
}: {
  item: KwcagItem;
  expanded: boolean;
  onToggle: () => void;
  renderAuditDetail: RenderAuditDetail;
  buttonRef: (element: HTMLButtonElement | null) => void;
}) {
  const detailId = `kwcag-${item.id}`;
  const tint = expanded ? "bg-paper-open" : "";
  const nodesText = formatFoundNodes(foundNodes(item));
  return (
    <>
      <tr className={tint}>
        <td className={`${cell} font-medium whitespace-nowrap text-clause tabular-nums`}>
          {item.id}
        </td>
        <td className={cell}>
          <button
            ref={buttonRef}
            type="button"
            aria-expanded={expanded}
            aria-controls={expanded ? detailId : undefined}
            onClick={onToggle}
            className="group flex w-full items-baseline gap-2 text-left font-medium text-ink"
          >
            <Chevron open={expanded} />
            <span className="group-hover:underline">{item.name}</span>
          </button>
          {/* 좁은 화면에서 접힌 발견 요소 열의 값. 화면 읽기 프로그램은 접힌 칸에서 같은 값을 읽는다 */}
          {nodesText && (
            <span aria-hidden="true" className="mt-0.5 ml-5 block text-xs text-ink-soft sm:hidden">
              발견 요소 {nodesText === "—" ? "기록 없음" : nodesText.replace(/^(\d+)/, "$1개")}
            </span>
          )}
        </td>
        <td className={`${cell} whitespace-nowrap ${STATUS_STYLE[item.status]}`}>
          {STATUS_LABEL[item.status]}
        </td>
        <td className={`${cell} ${numeric} ${foldSm}`}>
          <Folded below="sm">{nodesText}</Folded>
        </td>
      </tr>
      {expanded && (
        <tr id={detailId} className="bg-paper-open">
          <td className="border-b border-rule-soft" />
          <td className="border-b border-rule-soft px-2 pt-1 pb-5 sm:px-3" colSpan={COLUMNS - 1}>
            <ItemDetail item={item} renderAuditDetail={renderAuditDetail} />
          </td>
        </tr>
      )}
    </>
  );
}

function ItemDetail({
  item,
  renderAuditDetail,
}: {
  item: KwcagItem;
  renderAuditDetail: RenderAuditDetail;
}) {
  const scored = item.audits.filter(
    (audit) => audit.outcome !== "MANUAL" && audit.outcome !== "INFORMATIVE",
  );
  const violation = scored.filter((audit) => audit.relation === "VIOLATION");
  const related = scored.filter((audit) => audit.relation === "RELATED");
  const guidance = item.audits.filter(
    (audit) => audit.outcome === "MANUAL" || audit.outcome === "INFORMATIVE",
  );
  return (
    <div className="grid max-w-[72rem] gap-5">
      <dl className="grid max-w-[68ch] gap-3 text-sm leading-relaxed">
        <div>
          <dt className="text-[13px] font-semibold text-ink-muted">요구 사항 (원문)</dt>
          <dd className="text-ink">{item.requirement}</dd>
        </div>
        <div>
          <dt className="text-[13px] font-semibold text-ink-muted">자동 검사가 확인하는 범위</dt>
          <dd className="text-ink">
            {item.automatedScope ? (
              <InlineText text={item.automatedScope} links={false} />
            ) : (
              "자동 검사로 확인하지 않습니다. 직접 점검해야 하는 검사항목입니다."
            )}
          </dd>
        </div>
      </dl>
      {item.audits.length === 0 && (
        <p className="text-sm text-ink-muted">이 검사항목에 이은 Lighthouse audit이 없습니다.</p>
      )}
      {violation.length > 0 && (
        <AuditList
          heading={`위반으로 세는 audit ${violation.length}개`}
          audits={violation}
          renderAuditDetail={renderAuditDetail}
        />
      )}
      {related.length > 0 && (
        <AuditList
          heading={`참고 audit ${related.length}개`}
          note="권장 사항이라 실패해도 위반으로 세지 않고, 확인을 권합니다."
          audits={related}
          renderAuditDetail={renderAuditDetail}
        />
      )}
      {guidance.length > 0 && (
        <AuditList
          heading={`Lighthouse의 직접 확인 안내 ${guidance.length}개`}
          note="자동으로 판정하지 않고 사람이 확인하라고 안내하는 항목입니다."
          audits={guidance}
          renderAuditDetail={renderAuditDetail}
        />
      )}
    </div>
  );
}

interface ListedAudit {
  id: string;
  title: string;
  outcome: Outcome;
  nodeCount: number | null;
  /** 펼쳤을 때 상세 위에 적는 한 줄(근거, 매핑하지 않은 이유) */
  note: string | null;
}

function toListed(audit: KwcagLinkedAudit): ListedAudit {
  return {
    id: audit.id,
    title: audit.title,
    outcome: audit.outcome,
    nodeCount: audit.nodeCount,
    note: `근거: ${audit.basis}`,
  };
}

/**
 * 이은 audit 목록. 항목을 펼치면 그 audit의 설명과 위반 요소가 한 칸 들여 열린다.
 * 펼침은 화면 안의 상태다: URL의 open은 검사항목 하나만 가리킨다
 */
function AuditList({
  heading,
  labelledBy,
  note,
  audits,
  renderAuditDetail,
}: {
  /** 목록의 제목(h3). 없으면 labelledBy가 가리키는 바깥 제목이 목록의 이름이 된다 */
  heading?: string;
  labelledBy?: string;
  note?: string;
  audits: KwcagLinkedAudit[] | ListedAudit[];
  renderAuditDetail: RenderAuditDetail;
}) {
  const [openIds, setOpenIds] = useState<ReadonlySet<string>>(new Set());
  const headingId = useId();
  const listed = audits.map((audit) => ("basis" in audit ? toListed(audit) : audit));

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
    <div>
      {heading && (
        <h3 id={headingId} className="text-[13px] font-semibold text-ink-muted">
          {heading}
        </h3>
      )}
      {note && <p className="mt-1 max-w-[68ch] text-[13px] text-ink-muted">{note}</p>}
      <ul
        aria-labelledby={heading ? headingId : labelledBy}
        className="mt-2 border-t border-rule-soft"
      >
        {listed.map((audit) => {
          const expanded = openIds.has(audit.id);
          const panelId = `${headingId}-${audit.id}`;
          return (
            <li key={audit.id} className="border-b border-rule-soft">
              <button
                type="button"
                aria-expanded={expanded}
                aria-controls={expanded ? panelId : undefined}
                onClick={() => toggle(audit.id)}
                className="group flex w-full items-baseline gap-2 py-2.5 text-left text-sm text-ink"
              >
                <Chevron open={expanded} />
                <span className="min-w-0 flex-1 font-medium group-hover:underline">
                  <InlineText text={audit.title} links={false} />
                </span>
                <span className="shrink-0 text-right text-[13px] whitespace-nowrap">
                  <OutcomeText outcome={audit.outcome} nodeCount={audit.nodeCount} />
                </span>
              </button>
              {expanded && (
                <div id={panelId} className="grid gap-3 pb-5 pl-5">
                  <p className="text-xs text-ink-soft">
                    <span className="whitespace-nowrap">
                      Lighthouse audit <code>{audit.id}</code>
                    </span>
                    {audit.note && <> · {audit.note}</>}
                  </p>
                  {renderAuditDetail(audit.id)}
                </div>
              )}
            </li>
          );
        })}
      </ul>
    </div>
  );
}

function OutcomeText({ outcome, nodeCount }: { outcome: Outcome; nodeCount: number | null }) {
  const label = OUTCOME_LABEL[outcome];
  if (outcome === "FAILED") {
    return (
      <>
        <span className="font-semibold text-ink">{label}</span>
        <span className="text-ink-muted">
          {" "}
          · {nodeCount === null ? "요소 기록 없음" : `요소 ${nodeCount}개`}
        </span>
      </>
    );
  }
  if (outcome === "ERROR") {
    return <span className="font-semibold text-ink">{label}</span>;
  }
  return <span className="text-ink-soft">{label}</span>;
}

/** 이은 검사항목이 없는 접근성 audit. 실패·오류와 매핑에 없는 것만 한 줄씩, 나머지는 건수만 */
function Unmapped({
  kwcag,
  renderAuditDetail,
}: {
  kwcag: Kwcag;
  renderAuditDetail: RenderAuditDetail;
}) {
  const all = kwcag.unmappedAudits;
  if (all.length === 0) {
    return null;
  }
  const notable = notableUnmapped(kwcag);
  const rest = all.length - notable.length;
  const listed: ListedAudit[] = notable.map((audit) => ({
    id: audit.id,
    title: audit.title ?? audit.id,
    outcome: audit.outcome,
    nodeCount: audit.nodeCount,
    note:
      audit.reason === "NOT_IN_MAPPING"
        ? "이 매핑 판에 없는 audit입니다. Lighthouse가 바뀌어 새로 생긴 것일 수 있습니다."
        : audit.note,
  }));
  return (
    <section aria-labelledby="kwcag-unmapped-heading" className="mt-12">
      <h3 id="kwcag-unmapped-heading" className="text-base font-bold">
        KWCAG 검사항목이 없는 접근성 audit {all.length}개
      </h3>
      <p className="mt-1 max-w-[68ch] text-[13px] text-ink-muted">
        이 측정의 Lighthouse 접근성 audit 중 KWCAG 2.2에 대응하는 검사항목이 없는 것입니다.
        {listed.length > 0 && " 실패했거나 매핑에 없는 것만 적습니다."}
        {rest > 0 && ` 결과가 문제 없음·해당 요소 없음인 ${rest}개는 적지 않았습니다.`}
      </p>
      {listed.length > 0 && (
        <div className="mt-3">
          <AuditList
            labelledBy="kwcag-unmapped-heading"
            audits={listed}
            renderAuditDetail={renderAuditDetail}
          />
        </div>
      )}
    </section>
  );
}
