import { ItemLinks } from "../../kwcag";
import { EXAMPLE_REPORT } from "../model/example";
import { buildLedger, formatTenths } from "../model/ledger";
import { InlineText } from "../../../shared/ui/InlineText";
import { Folded, cell, foldMd, foldSm, head, numeric, totalCell } from "../../../shared/ui/ledger";

/** 예시 장부는 링크가 없어 검사항목 이름을 화면 읽기 프로그램에 따로 알리지 않는다 */
const NO_NAMES: ReadonlyMap<string, string> = new Map();

/**
 * 측정 요청 화면의 예시 장부. 실제 측정 하나의 접근성 감점 내역을 리포트 화면과 같은 열과 반올림으로 그린다.
 * 읽기 전용이라 행을 펼치지 않는다
 */
export function ExampleLedger() {
  const { category } = EXAMPLE_REPORT;
  const ledger = buildLedger(category);
  const nodeTotal = ledger.entries.reduce((total, entry) => total + entry.deduction.nodeCount, 0);
  return (
    <table className="w-full table-fixed border-collapse text-sm">
      <caption className="sr-only">
        예시 리포트의 접근성 감점 내역. 100점에서 항목마다 감점을 빼고, 마지막 잔액이 접근성
        점수입니다.
      </caption>
      <thead>
        <tr>
          <th scope="col" className={`${head} w-12 whitespace-nowrap ${foldSm}`}>
            <Folded below="sm">순번</Folded>
          </th>
          <th scope="col" className={head}>
            적요
          </th>
          <th scope="col" className={`${head} w-40 ${foldMd}`}>
            <Folded below="md">KWCAG</Folded>
          </th>
          <th scope="col" className={`${head} ${numeric} w-20 ${foldSm}`}>
            <Folded below="sm">위반 요소</Folded>
          </th>
          <th scope="col" className={`${head} ${numeric} w-16 sm:w-24`}>
            감점
          </th>
          <th scope="col" className={`${head} ${numeric} w-[4.5rem] sm:w-24`}>
            잔액
          </th>
        </tr>
      </thead>
      <tbody>
        <tr className="text-ink-muted">
          <td className={`${cell} ${foldSm}`} />
          <td className={cell}>만점에서 시작</td>
          <td className={`${cell} ${foldMd}`} />
          <td className={`${cell} ${foldSm}`} />
          <td className={cell} />
          <td className={`${cell} ${numeric} font-bold text-ink`}>100.0</td>
        </tr>
        {ledger.entries.map((entry, index) => (
          <tr key={entry.deduction.id}>
            <td className={`${cell} text-ink-soft ${foldSm}`}>
              <Folded below="sm">{index + 1}</Folded>
            </td>
            <td className={`${cell} font-medium text-ink`}>
              <InlineText text={entry.deduction.title ?? entry.deduction.id} links={false} />
              {/* 좁은 화면에서 접힌 열의 값을 눈으로 보이게 옮긴 줄. 화면 읽기 프로그램은 접힌 칸에서 같은 값을 읽는다 */}
              <span
                aria-hidden="true"
                className="mt-0.5 block text-xs font-normal text-ink-soft md:hidden"
              >
                <ItemLinks auditId={null} link={entry.deduction.kwcag} names={NO_NAMES} />
                <span className="whitespace-nowrap sm:hidden">
                  {" "}
                  · 위반 요소 {entry.deduction.nodeCount}개
                </span>
              </span>
            </td>
            <td className={`${cell} text-[13px] ${foldMd}`}>
              <Folded below="md">
                <ItemLinks auditId={null} link={entry.deduction.kwcag} names={NO_NAMES} />
              </Folded>
            </td>
            <td className={`${cell} ${numeric} ${foldSm}`}>
              <Folded below="sm">{entry.deduction.nodeCount}</Folded>
            </td>
            <td className={`${cell} ${numeric} font-bold text-debit`}>
              {entry.tenths === null ? "—" : `−${formatTenths(entry.tenths)}`}
            </td>
            <td className={`${cell} ${numeric} font-bold`}>
              {entry.balanceTenths === null ? "—" : formatTenths(entry.balanceTenths)}
            </td>
          </tr>
        ))}
        <tr className="font-extrabold">
          <td className={`${totalCell} ${foldSm}`} />
          <td className={totalCell}>현재 접근성 점수</td>
          <td className={`${totalCell} ${foldMd}`} />
          <td className={`${totalCell} ${numeric} ${foldSm}`}>
            <Folded below="sm">{nodeTotal}</Folded>
          </td>
          <td className={`${totalCell} ${numeric} text-debit`}>
            −{formatTenths(ledger.totalTenths)}
          </td>
          <td
            className={`${totalCell} ${numeric} text-xl leading-none tracking-[-0.02em] sm:text-[28px]`}
          >
            {ledger.score}.0
          </td>
        </tr>
      </tbody>
    </table>
  );
}
