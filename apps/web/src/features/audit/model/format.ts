const dateTime = new Intl.DateTimeFormat("ko-KR", {
  year: "numeric",
  month: "long",
  day: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
});

/** "2026년 12월 10일 14:32" (브라우저 시간대) */
export function formatDateTime(iso: string): string {
  const parts = Object.fromEntries(
    dateTime.formatToParts(new Date(iso)).map((part) => [part.type, part.value]),
  );
  return `${parts.year}년 ${parts.month} ${parts.day}일 ${parts.hour}:${parts.minute}`;
}

/** 경과 시간을 "1분 05초"처럼 쓴다 */
export function formatElapsed(ms: number): string {
  const seconds = Math.max(0, Math.floor(ms / 1000));
  const minutes = Math.floor(seconds / 60);
  const rest = String(seconds % 60).padStart(2, "0");
  return minutes > 0 ? `${minutes}분 ${rest}초` : `${seconds % 60}초`;
}

/** 화면에 보일 주소. 스킴과 끝의 "/"를 빼고, 퍼센트 인코딩을 풀고(한글 경로), 길면 가운데를 줄인다 */
export function displayUrl(url: string, max = 72): string {
  const bare = decode(url)
    .replace(/^https?:\/\//, "")
    .replace(/\/$/, "");
  if (bare.length <= max) {
    return bare;
  }
  const head = Math.ceil((max - 1) * 0.6);
  const tail = max - 1 - head;
  return `${bare.slice(0, head)}…${bare.slice(bare.length - tail)}`;
}

const CATEGORY_NAMES: Record<string, string> = {
  accessibility: "접근성",
  performance: "성능",
};

/** 카테고리 이름. 알려진 카테고리는 화면 용어로, 나머지는 Lighthouse 이름으로 */
export function categoryName(id: string, title: string | null): string {
  return CATEGORY_NAMES[id] ?? title ?? id;
}

/** 측정 방식 설명. 성능을 재면 3회 중 성능 점수가 가운데인 실행을 저장한다 (architecture.md 5절) */
export function runDescription(categoryIds: string[]): string {
  return categoryIds.includes("performance") ? "3회 측정 중 성능 점수가 가운데인 실행" : "1회 측정";
}

/** details 표 칸 하나를 글자로 쓴다. 값 종류는 칸의 type, 없으면 열의 valueType을 따른다. 단위는 Lighthouse 한국어 문구(displayValue)와 맞춘다 */
export function formatCell(
  cell: { type: string | null; text: string | null; number: number | null },
  valueType: string | null,
): string {
  if (cell.number === null) {
    return cell.text ?? "";
  }
  const type = cell.type ?? valueType;
  if (type === "bytes") {
    return `${(cell.number / 1024).toLocaleString("ko-KR", { maximumFractionDigits: 1 })}KiB`;
  }
  if (type === "ms" || type === "timespanMs") {
    return `${Math.round(cell.number).toLocaleString("ko-KR")}밀리초`;
  }
  return cell.number.toLocaleString("ko-KR", { maximumFractionDigits: 3 });
}

function decode(url: string): string {
  try {
    return decodeURI(url);
  } catch {
    return url;
  }
}

/**
 * api가 언제나 요청하는 카테고리(api `AuditService.CATEGORIES`). 측정 중·실패라 리포트가 없어도
 * 완료 화면과 같은 탭과 장부 격자를 그리는 데 쓴다
 */
export const REQUESTED_CATEGORIES = ["accessibility", "performance"] as const;

const METRIC_ABBREVIATIONS: Record<string, string> = {
  "first-contentful-paint": "FCP",
  "largest-contentful-paint": "LCP",
  "total-blocking-time": "TBT",
  "cumulative-layout-shift": "CLS",
  "speed-index": "SI",
};

/**
 * audit을 고치면 지표를 얼마나 줄일 수 있는지(api `contributors.audits[].savings`). CLS는 이동 점수, 나머지는 밀리초다.
 * 0 이하면 Lighthouse가 관련은 있다고 봤지만 양을 추정하지 않은 것이라 null
 */
export function formatSavings(acronym: string, savings: number): string | null {
  if (savings <= 0) {
    return null;
  }
  if (acronym === "CLS") {
    return `${savings.toLocaleString("ko-KR", { maximumFractionDigits: 3 })} 감소 가능`;
  }
  return `${Math.round(savings).toLocaleString("ko-KR")}밀리초 단축 가능`;
}

/** 성능 지표의 약칭(FCP, LCP 등). 모르는 지표면 null */
export function metricAbbreviation(id: string): string | null {
  return METRIC_ABBREVIATIONS[id] ?? null;
}
