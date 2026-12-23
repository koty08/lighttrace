import { Link, useNavigate } from "@tanstack/react-router";
import { useEffect, useRef, useState } from "react";
import type { ReactNode } from "react";
import { ItemLinks, KWCAG_TAB, KwcagItems, KwcagTable, itemNames, statusCounts } from "../../kwcag";
import type { Audit } from "../api/queries";
import { describeFailure } from "../model/failure";
import {
  REQUESTED_CATEGORIES,
  categoryName,
  formatElapsed,
  metricAbbreviation,
} from "../model/format";
import { buildLedger, formatTenths } from "../model/ledger";
import type { Category, LedgerEntry } from "../model/ledger";
import type { ReportSearch } from "../model/search";
import { AuditDetail } from "./AuditDetail";
import { Chevron } from "../../../shared/ui/Chevron";
import { InlineText } from "../../../shared/ui/InlineText";
import { Folded, cell, foldMd, foldSm, head, numeric } from "../../../shared/ui/ledger";
import { Remeasure } from "./Remeasure";
import { useNow } from "./useNow";

interface LedgerProps {
  audit: Audit;
  /** 고른 카테고리의 리포트. 측정 중·실패면 리포트가 없어 undefined */
  category: Category | undefined;
  search: ReportSearch;
}

interface Tab {
  id: string;
  /** 좁은 화면에서는 "감점 내역"·"검사항목"을 빼고 짧게 보여 준다(세 탭이 한 줄에 들어오게) */
  label: ReactNode;
}

/** 좁은 화면에서 탭 이름을 줄일 때 빠지는 부분 */
function Long({ children }: { children: ReactNode }) {
  return <span className="max-sm:hidden">{children}</span>;
}

/**
 * 오른쪽 영역: 카테고리 탭, 감점 장부, 감점 없는 개선 제안. 접근성 탭 옆에는 KWCAG 검사항목 탭이 있다.
 * 측정 중·실패일 때도 완료 화면과 같은 탭과 열로 그려, 측정이 끝나면 칸만 채워지고 격자는 움직이지 않는다
 */
export function LedgerSection({ audit, category, search }: LedgerProps) {
  const kwcag = audit.status === "COMPLETED" ? audit.kwcag : null;
  const showKwcag = search.category === KWCAG_TAB && kwcag !== null && category !== undefined;
  const shownId = showKwcag ? KWCAG_TAB : category?.id;

  // 장부는 측정 중이던 화면에서 측정이 끝나는 순간에만 찍힌다(.ledger-stamp). 끝난 리포트를 열거나
  // 탭을 바꿔 행이 다시 그려질 때는 찍지 않는다. 상태 변화는 렌더 중에 비교해 첫 완료 화면부터 반영한다.
  // 검사항목 탭은 장부가 아니라 찍지 않는다
  const [previousStatus, setPreviousStatus] = useState(audit.status);
  const [printing, setPrinting] = useState<string | null>(null);
  if (audit.status !== previousStatus) {
    setPreviousStatus(audit.status);
    if (previousStatus === "PENDING" && audit.status === "COMPLETED" && category && !showKwcag) {
      setPrinting(category.id);
    }
  } else if (printing !== null && shownId !== printing) {
    setPrinting(null);
  }

  if (audit.status === "COMPLETED" && category) {
    const tabs = withKwcagTab(
      audit.categories.map((candidate) => ({
        id: candidate.id,
        label: (
          <>
            {categoryName(candidate.id, candidate.title)} <Long>감점 내역</Long>{" "}
            {candidate.deductions.length}건
          </>
        ),
      })),
      kwcag && (
        <>
          KWCAG <Long>검사항목</Long> 위반 {statusCounts(kwcag).VIOLATION}개
        </>
      ),
    );
    if (showKwcag) {
      return (
        <LedgerFrame heading="KWCAG 검사항목">
          <CategoryTabs auditId={audit.id} tabs={tabs} selected={KWCAG_TAB} />
          <KwcagItems
            auditId={audit.id}
            kwcag={kwcag}
            lighthouseVersion={audit.lighthouseVersion}
            openId={search.open}
            renderAuditDetail={(lighthouseAuditId) => (
              <AuditDetail
                audit={audit}
                lighthouseAuditId={lighthouseAuditId}
                kind="accessibility"
                level={4}
              />
            )}
          />
        </LedgerFrame>
      );
    }
    return (
      <LedgerFrame>
        <CategoryTabs auditId={audit.id} tabs={tabs} selected={category.id} />
        <CompletedLedger
          audit={audit}
          category={category}
          openId={search.open}
          stamped={printing === category.id}
        />
        <Suggestions audit={audit} category={category} openId={search.open} />
      </LedgerFrame>
    );
  }
  // 측정 중·실패: 리포트가 없으므로 api가 늘 요청하는 카테고리로 탭을 그린다. 검사항목 탭도 접근성을 재면 생긴다
  const selected =
    search.category === KWCAG_TAB
      ? KWCAG_TAB
      : (REQUESTED_CATEGORIES.find((id) => id === search.category) ?? REQUESTED_CATEGORIES[0]);
  const tabs = withKwcagTab(
    REQUESTED_CATEGORIES.map((id) => ({
      id,
      label: (
        <>
          {categoryName(id, null)} <Long>감점 내역</Long>
        </>
      ),
    })),
    <>
      KWCAG <Long>검사항목</Long>
    </>,
  );
  const rows = (variant: Variant) =>
    audit.status === "FAILED" ? (
      <FailedRows audit={audit} variant={variant} />
    ) : audit.status === "COMPLETED" ? (
      <EmptyRows audit={audit} variant={variant} />
    ) : (
      <PendingRows audit={audit} variant={variant} />
    );
  if (selected === KWCAG_TAB) {
    return (
      <LedgerFrame heading="KWCAG 검사항목">
        <CategoryTabs auditId={audit.id} tabs={tabs} selected={selected} />
        <KwcagTable caption="KWCAG 검사항목">
          <tbody>{rows("kwcag")}</tbody>
        </KwcagTable>
      </LedgerFrame>
    );
  }
  const variant = variantOf(selected);
  return (
    <LedgerFrame>
      <CategoryTabs auditId={audit.id} tabs={tabs} selected={selected} />
      <LedgerTable variant={variant} caption={`${categoryName(selected, null)} 감점 내역`}>
        <StartRow variant={variant} />
        {rows(variant)}
      </LedgerTable>
    </LedgerFrame>
  );
}

/** 검사항목 탭을 접근성 탭 바로 뒤에 넣는다. label이 null이면(접근성 결과가 없으면) 넣지 않는다 */
function withKwcagTab(tabs: Tab[], label: ReactNode): Tab[] {
  if (label === null) {
    return tabs;
  }
  const index = tabs.findIndex((tab) => tab.id === "accessibility");
  if (index === -1) {
    return tabs;
  }
  return [...tabs.slice(0, index + 1), { id: KWCAG_TAB, label }, ...tabs.slice(index + 1)];
}

function LedgerFrame({
  heading = "감점 내역",
  children,
}: {
  heading?: string;
  children: ReactNode;
}) {
  return (
    <section aria-labelledby="ledger-heading" className="min-w-0 px-4 py-4 sm:px-8 sm:py-6">
      <h2 id="ledger-heading" className="sr-only">
        {heading}
      </h2>
      {children}
    </section>
  );
}

function CategoryTabs({
  auditId,
  tabs,
  selected,
}: {
  auditId: string;
  tabs: Tab[];
  selected: string;
}) {
  return (
    <nav aria-label="카테고리" className="flex overflow-x-auto border-b border-ink">
      {tabs.map((tab) => {
        const current = tab.id === selected;
        return (
          <Link
            key={tab.id}
            to="/audits/$auditId"
            params={{ auditId }}
            search={(prev) => ({ ...prev, category: tab.id, open: undefined })}
            resetScroll={false}
            aria-current={current ? "page" : undefined}
            className={
              current
                ? "-mb-px shrink-0 border border-ink border-b-paper bg-paper px-2.5 py-2 text-sm font-bold text-ink sm:px-4"
                : "shrink-0 border border-transparent px-2.5 py-2 text-sm text-ink-muted hover:text-ink hover:underline sm:px-4"
            }
          >
            {tab.label}
          </Link>
        );
      })}
    </nav>
  );
}

/** 장부 표의 열 구성. kwcag는 측정 중·실패일 때 검사항목 탭에 그리는 같은 상태 행에만 쓴다 */
type Variant = "accessibility" | "metric" | "kwcag";

function variantOf(categoryId: string): "accessibility" | "metric" {
  return categoryId === "performance" ? "metric" : "accessibility";
}

function columnCount(variant: Variant): number {
  return variant === "metric" ? 5 : 6;
}

/** 측정이 끝나 장부가 찍힐 때 행마다 잉크 자국이 지나간다 (styles.css `.ledger-stamp`). 펼친 상세 행에는 붙이지 않는다 */
const stamp = "ledger-stamp";

/**
 * 장부 표. 열 너비를 머리글에서 정하고 table-layout: fixed로 고정해, 행을 펼치거나 측정이 끝나 칸이 채워져도
 * 열이 움직이거나 제목 줄바꿈이 바뀌지 않는다
 */
function LedgerTable({
  variant,
  caption,
  tableRef,
  children,
}: {
  variant: Variant;
  caption: string;
  tableRef?: React.Ref<HTMLTableElement>;
  children: ReactNode;
}) {
  return (
    <table ref={tableRef} className="w-full table-fixed border-collapse text-sm">
      <caption className="sr-only">{caption}</caption>
      <thead>
        <tr>
          <th scope="col" className={`${head} w-12 whitespace-nowrap ${foldSm}`}>
            <Folded below="sm">순번</Folded>
          </th>
          <th scope="col" className={head}>
            적요
          </th>
          {variant === "accessibility" && (
            <>
              <th scope="col" className={`${head} w-40 ${foldMd}`}>
                <Folded below="md">KWCAG</Folded>
              </th>
              <th scope="col" className={`${head} ${numeric} w-20 ${foldSm}`}>
                <Folded below="sm">위반 요소</Folded>
              </th>
            </>
          )}
          {variant === "metric" && (
            <th scope="col" className={`${head} ${numeric} w-28 ${foldSm}`}>
              <Folded below="sm">측정값</Folded>
            </th>
          )}
          <th scope="col" className={`${head} ${numeric} w-16 sm:w-24`}>
            감점
          </th>
          <th scope="col" className={`${head} ${numeric} w-[4.5rem] sm:w-24`}>
            잔액
          </th>
        </tr>
      </thead>
      <tbody>{children}</tbody>
    </table>
  );
}

/**
 * 가운데 열(KWCAG, 위반 요소, 측정값)의 빈 칸. 이 열들은 좁은 화면에서 숨으므로 colSpan으로 묶지 않고
 * 머리글과 같은 반응형 클래스로 한 칸씩 둔다 (묶으면 숨은 열만큼 뒤 칸이 밀린다)
 */
function MiddleCells({
  variant,
  className = cell,
}: {
  variant: "accessibility" | "metric";
  className?: string;
}) {
  if (variant === "accessibility") {
    return (
      <>
        <td className={`${className} ${foldMd}`} />
        <td className={`${className} ${foldSm}`} />
      </>
    );
  }
  return <td className={`${className} ${foldSm}`} />;
}

function rowIndex(index: number): React.CSSProperties {
  return { "--row": index } as React.CSSProperties;
}

function StartRow({
  variant,
  stamped = false,
}: {
  variant: "accessibility" | "metric";
  stamped?: boolean;
}) {
  return (
    <tr className={`text-ink-muted ${stamped ? stamp : ""}`} style={rowIndex(0)}>
      <td className={`${cell} ${foldSm}`} />
      <td className={cell}>만점에서 시작</td>
      <MiddleCells variant={variant} />
      <td className={cell} />
      <td className={`${cell} ${numeric} font-bold text-ink`}>100.0</td>
    </tr>
  );
}

function CompletedLedger({
  audit,
  category,
  openId,
  stamped,
}: {
  audit: Audit;
  category: Category;
  openId: string | undefined;
  stamped: boolean;
}) {
  const navigate = useNavigate();
  const ledger = buildLedger(category);
  const variant = variantOf(category.id);
  const columns = columnCount(variant);
  const name = categoryName(category.id, category.title);
  const buttons = useRef(new Map<string, HTMLButtonElement>());
  const table = useRef<HTMLTableElement>(null);
  const rowStamp = stamped ? stamp : "";
  const ids = ledger.entries.map((entry) => entry.deduction.id);
  const names = itemNames(audit.kwcag);

  function open(id: string | undefined) {
    void navigate({
      to: "/audits/$auditId",
      params: { auditId: audit.id },
      search: (prev) => ({ ...prev, open: id }),
      replace: true,
      resetScroll: false,
    });
  }

  // J/K로 다음·이전 감점 항목을 펼친다. 장부 행의 펼침 버튼에 포커스가 있을 때만 동작해,
  // 다른 곳(펼친 상세 안 포함)에서 누른 글자나 음성 입력이 단축키로 잡히지 않게 한다 (WCAG 2.1.4).
  // 펼친 상세 안의 원인 목록에서 누른 J가 행을 닫아 열어 둔 원인을 잃지 않게 하는 것이기도 하다. 조합 키는 무시한다
  useEffect(() => {
    const element = table.current;
    function onKeyDown(event: KeyboardEvent) {
      if (
        event.defaultPrevented ||
        event.altKey ||
        event.ctrlKey ||
        event.metaKey ||
        ids.length === 0 ||
        (event.code !== "KeyJ" && event.code !== "KeyK") ||
        ![...buttons.current.values()].some((button) => button === event.target)
      ) {
        return;
      }
      event.preventDefault();
      const current = openId === undefined ? -1 : ids.indexOf(openId);
      const next =
        event.code === "KeyJ"
          ? Math.min(current + 1, ids.length - 1)
          : Math.max(current === -1 ? 0 : current - 1, 0);
      const id = ids[next]!;
      open(id);
      const button = buttons.current.get(id);
      button?.focus();
      button?.scrollIntoView({ block: "nearest" });
    }
    element?.addEventListener("keydown", onKeyDown);
    return () => element?.removeEventListener("keydown", onKeyDown);
  });

  return (
    <LedgerTable
      variant={variant}
      tableRef={table}
      caption={`${name} 감점 내역. 100점에서 항목마다 감점을 빼고, 마지막 잔액이 ${name} 점수입니다.`}
    >
      <StartRow variant={variant} stamped={stamped} />
      {ledger.entries.map((entry, index) => (
        <EntryRows
          key={entry.deduction.id}
          audit={audit}
          entry={entry}
          index={index}
          variant={variant}
          columns={columns}
          names={names}
          expanded={entry.deduction.id === openId}
          stamped={stamped}
          onToggle={() => open(entry.deduction.id === openId ? undefined : entry.deduction.id)}
          buttonRef={(element) => {
            if (element) {
              buttons.current.set(entry.deduction.id, element);
            } else {
              buttons.current.delete(entry.deduction.id);
            }
          }}
        />
      ))}
      <tr className={`font-extrabold ${rowStamp}`} style={rowIndex(ledger.entries.length + 1)}>
        <td className={`border-b-2 border-ink px-2 py-3 sm:px-3 ${foldSm}`} />
        <td className="border-b-2 border-ink px-2 py-3 sm:px-3 align-baseline">
          현재 {name} 점수
          {ledger.entries.length > 0 && (
            <span className="ml-2 hidden rounded-[2px] border border-ink px-1.5 text-[11px] font-medium md:inline-block">
              항목에서 <kbd>J</kbd>/<kbd>K</kbd>로 이동
            </span>
          )}
          {ledger.entries.length === 0 && (
            <span className="mt-0.5 block text-xs font-normal text-ink-soft">
              감점 없음 · 통과한 audit {category.passedCount}개
            </span>
          )}
          {variant === "metric" && <PassedMetrics category={category} />}
          {ledger.score === null && (
            <span className="mt-0.5 block text-xs font-normal text-ink-soft">
              오류로 점수를 내지 못한 항목이 있어 Lighthouse가 점수를 매기지 않았습니다
            </span>
          )}
        </td>
        {variant === "accessibility" && (
          <>
            <td className={`border-b-2 border-ink px-2 py-3 sm:px-3 ${foldMd}`} />
            <td
              className={`border-b-2 border-ink px-2 py-3 align-baseline sm:px-3 ${numeric} ${foldSm}`}
            >
              <Folded below="sm">
                {ledger.entries.reduce((total, entry) => total + entry.deduction.nodeCount, 0)}
              </Folded>
            </td>
          </>
        )}
        {variant === "metric" && (
          <td className={`border-b-2 border-ink px-2 py-3 sm:px-3 ${foldSm}`} />
        )}
        <td
          className={`border-b-2 border-ink px-2 py-3 sm:px-3 align-baseline ${ledger.totalTenths > 0 ? "text-debit" : "text-ink-muted"} ${numeric}`}
        >
          {ledger.totalTenths > 0 ? `−${formatTenths(ledger.totalTenths)}` : "0.0"}
        </td>
        <td
          className={`border-b-2 border-ink px-2 py-3 align-baseline text-xl leading-none tracking-[-0.02em] sm:px-3 sm:text-[28px] ${numeric}`}
        >
          {ledger.score === null ? (
            <span className="text-base">점수 없음</span>
          ) : (
            `${ledger.score}.0`
          )}
        </td>
      </tr>
      {ledger.adjustmentTenths !== 0 && (
        <tr>
          <td className={foldSm} />
          <td colSpan={columns - 1} className="px-2 pt-2 text-xs text-ink-soft sm:px-3">
            감점은 0.1점 단위로 반올림했습니다. Lighthouse가 카테고리 점수를 정수로 반올림해 생긴{" "}
            {formatTenths(Math.abs(ledger.adjustmentTenths))}점 차이는{" "}
            {ledger.adjustmentTenths > 0
              ? "버려진 소수 부분이 큰 항목부터 0.1점씩 더해"
              : "소수 부분이 작은 항목부터 0.1점씩 빼"}{" "}
            합계를 점수에 맞췄습니다.
          </td>
        </tr>
      )}
    </LedgerTable>
  );
}

function EntryRows({
  audit,
  entry,
  index,
  variant,
  columns,
  names,
  expanded,
  stamped,
  onToggle,
  buttonRef,
}: {
  audit: Audit;
  entry: LedgerEntry;
  index: number;
  variant: "accessibility" | "metric";
  columns: number;
  /** KWCAG 검사항목 번호 → 이름 */
  names: ReadonlyMap<string, string>;
  expanded: boolean;
  stamped: boolean;
  onToggle: () => void;
  buttonRef: (element: HTMLButtonElement | null) => void;
}) {
  const { deduction } = entry;
  const detailId = `detail-${deduction.id}`;
  // 이은 검사항목 번호는 링크다. 링크가 없는 칸(사유 글자)은 다른 접는 열처럼 칸에서 읽힌다
  const kwcagLinked = (deduction.kwcag?.items.length ?? 0) > 0;
  const kwcagText = <ItemLinks auditId={audit.id} link={deduction.kwcag} names={names} roomy />;
  const tint = expanded ? "bg-paper-open" : "";
  return (
    <>
      <tr className={`${stamped ? stamp : ""} ${tint}`} style={rowIndex(index + 1)}>
        <td className={`${cell} text-ink-soft ${foldSm}`}>
          <Folded below="sm">{index + 1}</Folded>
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
            <span className="group-hover:underline">
              <InlineText text={deduction.title ?? deduction.id} links={false} />
            </span>
          </button>
          {/*
            좁은 화면에서 접힌 열의 값을 옮긴 줄. 위반 요소·측정값·KWCAG 사유 글자는 화면 읽기 프로그램이 접힌 칸에서
            읽으므로 aria-hidden이다. KWCAG 번호는 링크라 접힌 칸에서는 빼고(보이지 않는 링크에 포커스가 가지 않게)
            이 줄에서만 읽고 누른다
          */}
          <span className="mt-0.5 ml-5 block text-xs text-ink-soft md:hidden">
            {variant === "accessibility" ? (
              <>
                {kwcagLinked ? kwcagText : <span aria-hidden="true">{kwcagText}</span>}
                <span aria-hidden="true" className="whitespace-nowrap sm:hidden">
                  {" "}
                  · 위반 요소 {deduction.nodeCount}개
                </span>
              </>
            ) : (
              <span aria-hidden="true" className="sm:hidden">
                {deduction.displayValue}
              </span>
            )}
          </span>
        </td>
        {variant === "accessibility" && (
          <>
            <td className={`${cell} text-[13px] ${foldMd}`}>
              {kwcagLinked ? (
                <span className="max-md:hidden">
                  <ItemLinks auditId={audit.id} link={deduction.kwcag} names={names} />
                </span>
              ) : (
                <Folded below="md">{kwcagText}</Folded>
              )}
            </td>
            <td className={`${cell} ${numeric} ${foldSm}`}>
              <Folded below="sm">{deduction.nodeCount}</Folded>
            </td>
          </>
        )}
        {variant === "metric" && (
          <td className={`${cell} ${numeric} ${foldSm}`}>
            <Folded below="sm">{deduction.displayValue ?? "—"}</Folded>
          </td>
        )}
        <td className={`${cell} ${numeric} font-bold text-debit`}>
          {entry.tenths === null ? (
            <span className="text-xs font-semibold">점수 없음</span>
          ) : (
            `−${formatTenths(entry.tenths)}`
          )}
        </td>
        <td className={`${cell} ${numeric} font-bold`}>
          {entry.balanceTenths === null ? "—" : formatTenths(entry.balanceTenths)}
        </td>
      </tr>
      {expanded && (
        <tr id={detailId} className="bg-paper-open">
          <td className={`border-b border-rule-soft ${foldSm}`} />
          <td className="border-b border-rule-soft px-2 pt-1 pb-5 sm:px-3" colSpan={columns - 1}>
            {variant === "accessibility" && (
              <p className="mb-3 text-xs text-ink-soft">
                Lighthouse audit <code>{deduction.id}</code>
              </p>
            )}
            <AuditDetail
              audit={audit}
              lighthouseAuditId={deduction.id}
              kind={variant === "accessibility" ? "accessibility" : "performance"}
            />
          </td>
        </tr>
      )}
    </>
  );
}

function PendingRows({ audit, variant }: { audit: Audit; variant: Variant }) {
  const now = useNow(true);
  const elapsed = now - new Date(audit.requestedAt).getTime();
  return (
    <tr>
      <LeadCell variant={variant} />
      <td className={cell}>
        <span className="font-semibold">측정 중</span>
        <span className="mt-0.5 block text-xs text-ink-soft">
          {formatElapsed(elapsed)} 지났습니다. 보통 1~3분 걸리고, 끝나면 이 자리에{" "}
          {variant === "kwcag" ? "검사항목별 결과가 나옵니다." : "감점 내역이 찍힙니다."}
        </span>
      </td>
      <TailCells variant={variant} pending />
    </tr>
  );
}

/** 측정 중·실패 행의 첫 칸. 장부는 순번(좁은 화면에서 접힘), 검사항목 표는 번호 */
function LeadCell({ variant }: { variant: Variant }) {
  return <td className={variant === "kwcag" ? cell : `${cell} ${foldSm}`} />;
}

/** 측정 중·실패 행의 적요 뒤 칸들. 측정 중이면 값 자리에 …, 아니면 점수 없음 */
function TailCells({ variant, pending = false }: { variant: Variant; pending?: boolean }) {
  if (variant === "kwcag") {
    return (
      <>
        <td className={`${cell} text-ink-soft`}>{pending ? "…" : "—"}</td>
        <td className={`${cell} ${foldSm}`} />
      </>
    );
  }
  return (
    <>
      <MiddleCells variant={variant} />
      {pending ? (
        <>
          <td className={`${cell} ${numeric} text-ink-soft`}>…</td>
          <td className={`${cell} ${numeric} text-ink-soft`}>…</td>
        </>
      ) : (
        <>
          <td className={cell} />
          <td className={`${cell} ${numeric} font-bold`}>점수 없음</td>
        </>
      )}
    </>
  );
}

function FailedRows({ audit, variant }: { audit: Audit; variant: Variant }) {
  const error = audit.error;
  return (
    <tr className="bg-debit-wash">
      <LeadCell variant={variant} />
      <td className={cell}>
        <span className="font-bold text-debit">측정 실패</span>
        {error && (
          <>
            <span className="mt-1 block text-ink">{describeFailure(error.code)}</span>
            <span className="mt-1 block text-xs text-ink-muted">
              <code>{error.code}</code>
              {error.message && <> · {error.message}</>}
            </span>
          </>
        )}
        <Remeasure url={audit.url} />
      </td>
      <TailCells variant={variant} />
    </tr>
  );
}

/** 측정은 끝났지만 결과에 리포트(LHR)가 없을 때. 계약상 SUCCESS 결과의 lhr는 필수가 아니다 */
function EmptyRows({ audit, variant }: { audit: Audit; variant: Variant }) {
  return (
    <tr>
      <LeadCell variant={variant} />
      <td className={cell}>
        <span className="font-semibold">리포트 내용 없음</span>
        <span className="mt-1 block text-ink">
          측정은 끝났지만 결과에 리포트가 담기지 않았습니다. 다시 측정해 보세요.
        </span>
        <Remeasure url={audit.url} />
      </td>
      <TailCells variant={variant} />
    </tr>
  );
}

function Suggestions({
  audit,
  category,
  openId,
}: {
  audit: Audit;
  category: Category;
  openId: string | undefined;
}) {
  const navigate = useNavigate();
  if (category.suggestions.length === 0) {
    return null;
  }
  return (
    <section aria-labelledby="suggestions-heading" className="mt-12">
      <h3 id="suggestions-heading" className="text-base font-bold">
        감점 없는 개선 제안 {category.suggestions.length}건
      </h3>
      <p className="mt-1 text-[13px] text-ink-muted">
        점수에는 들어가지 않지만 고치면 페이지가 나아지는 항목입니다.
      </p>
      <table className="mt-3 w-full table-fixed border-collapse text-sm">
        <caption className="sr-only">감점 없는 개선 제안</caption>
        <thead>
          <tr>
            <th scope="col" className={head}>
              적요
            </th>
            <th scope="col" className={`${head} w-36 text-right sm:w-60`}>
              예상 효과
            </th>
          </tr>
        </thead>
        <tbody>
          {category.suggestions.map((suggestion) => {
            const expanded = suggestion.id === openId;
            const detailId = `detail-${suggestion.id}`;
            return (
              <SuggestionRows
                key={suggestion.id}
                expanded={expanded}
                detailId={detailId}
                title={suggestion.title ?? suggestion.id}
                effect={suggestion.displayValue}
                onToggle={() =>
                  void navigate({
                    to: "/audits/$auditId",
                    params: { auditId: audit.id },
                    search: (prev) => ({ ...prev, open: expanded ? undefined : suggestion.id }),
                    replace: true,
                    resetScroll: false,
                  })
                }
              >
                <AuditDetail
                  audit={audit}
                  lighthouseAuditId={suggestion.id}
                  kind={
                    variantOf(category.id) === "accessibility" ? "accessibility" : "performance"
                  }
                />
              </SuggestionRows>
            );
          })}
        </tbody>
      </table>
    </section>
  );
}

function SuggestionRows({
  expanded,
  detailId,
  title,
  effect,
  onToggle,
  children,
}: {
  expanded: boolean;
  detailId: string;
  title: string;
  effect: string | null;
  onToggle: () => void;
  children: ReactNode;
}) {
  return (
    <>
      <tr className={expanded ? "bg-paper-open" : ""}>
        <td className={cell}>
          <button
            type="button"
            aria-expanded={expanded}
            aria-controls={expanded ? detailId : undefined}
            onClick={onToggle}
            className="group flex w-full items-baseline gap-2 text-left text-ink"
          >
            <Chevron open={expanded} />
            <span className="group-hover:underline">
              <InlineText text={title} links={false} />
            </span>
          </button>
        </td>
        <td className={`${cell} text-right text-ink-muted`}>{effect ?? "—"}</td>
      </tr>
      {expanded && (
        <tr id={detailId} className="bg-paper-open">
          <td className="border-b border-rule-soft px-3 pt-1 pb-5 pl-8" colSpan={2}>
            {children}
          </td>
        </tr>
      )}
    </>
  );
}

/**
 * 감점 없이 통과한 성능 지표와 그 측정값. 성능 탭은 감점된 지표만 행이 되므로,
 * 통과한 지표의 값은 현재 점수 행 아래에 적어 다섯 지표 값이 모두 화면에 남게 한다
 */
function PassedMetrics({ category }: { category: Category }) {
  const deducted = new Set(category.deductions.map((deduction) => deduction.id));
  const passed = category.metrics.filter((metric) => !deducted.has(metric.id));
  if (passed.length === 0) {
    return null;
  }
  return (
    <span className="mt-0.5 block text-xs font-normal text-ink-soft">
      통과한 지표{" "}
      {passed.map((metric, index) => {
        const abbreviation = metricAbbreviation(metric.id);
        const name = metric.title ?? metric.id;
        return (
          <span key={metric.id} className="whitespace-nowrap">
            {index > 0 && " · "}
            {abbreviation ? <abbr title={name}>{abbreviation}</abbr> : name}{" "}
            {metric.displayValue ?? "—"}
          </span>
        );
      })}
    </span>
  );
}
