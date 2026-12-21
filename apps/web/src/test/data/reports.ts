// 실제 측정(www.naver.com, 2026-12-10, Lighthouse 13.7.0)에서 가져온 리포트 테스트 데이터.
// 개선 제안은 3건, 위반 요소는 12개로 줄였다. 단위 테스트(src/test/fixtures.ts)와 E2E(e2e/fixtures.ts)가 함께 쓴다.
// 성능 지표의 원인 목록(contributors)과 LCP 분석은 같은 페이지의 2026-12-11 측정에서 가져왔다
// (12-10 측정은 worker가 metricSavings를 저장하기 전이라 원인 정보가 없다). 원인 목록은 5개로 줄였다
import type { components } from "../../shared/api/schema";
import { COMPLETED_KWCAG } from "./kwcag";

type Audit = components["schemas"]["AuditResponse"];
type LighthouseAudit = components["schemas"]["LighthouseAuditResponse"];

export const COMPLETED_AUDIT: Audit = {
  id: "01JF3K8Z5Q9X7V2M4N6P8R0T1W",
  url: "https://www.naver.com",
  status: "COMPLETED",
  requestedAt: "2026-12-10T09:58:37.558990Z",
  measuredAt: "2026-12-10T09:59:15.783Z",
  scores: {
    performance: 0.56,
    accessibility: 0.85,
  },
  lighthouseVersion: "13.7.0",
  categories: [
    {
      id: "accessibility",
      title: "접근성",
      score: 0.85,
      passedCount: 25,
      deductions: [
        {
          id: "aria-required-children",
          title: "역할에 필요한 하위 역할 포함",
          score: 0,
          scoreDisplayMode: "binary",
          weight: 10,
          deduction: 4.5455,
          nodeCount: 1,
          displayValue: null,
          kwcag: { items: [{ id: "8.2.1", relation: "VIOLATION" }], unmappedReason: null },
        },
        {
          id: "meta-viewport",
          title: "화면 확대 막지 않기",
          score: 0,
          scoreDisplayMode: "binary",
          weight: 10,
          deduction: 4.5455,
          nodeCount: 1,
          displayValue: null,
          kwcag: { items: [], unmappedReason: "NO_KWCAG_ITEM" },
        },
        {
          id: "link-name",
          title: "링크의 이름 제공",
          score: 0,
          scoreDisplayMode: "binary",
          weight: 7,
          deduction: 3.1818,
          nodeCount: 18,
          displayValue: null,
          kwcag: {
            items: [
              { id: "6.4.3", relation: "VIOLATION" },
              { id: "5.1.1", relation: "VIOLATION" },
            ],
            unmappedReason: null,
          },
        },
        {
          id: "heading-order",
          title: "제목 단계를 건너뛰지 않고 차례대로 사용",
          score: 0,
          scoreDisplayMode: "binary",
          weight: 3,
          deduction: 1.3636,
          nodeCount: 1,
          displayValue: null,
          kwcag: { items: [{ id: "6.4.2", relation: "RELATED" }], unmappedReason: null },
        },
        {
          id: "landmark-one-main",
          title: "주요 콘텐츠 영역(`<main>`) 제공",
          score: 0,
          scoreDisplayMode: "binary",
          weight: 3,
          deduction: 1.3636,
          nodeCount: 1,
          displayValue: null,
          kwcag: { items: [], unmappedReason: "NO_KWCAG_ITEM" },
        },
      ],
      suggestions: [],
      metrics: [],
    },
    {
      id: "performance",
      title: "성능",
      score: 0.56,
      passedCount: 1,
      deductions: [
        {
          id: "largest-contentful-paint",
          title: "Largest Contentful Paint",
          score: 0,
          scoreDisplayMode: "numeric",
          weight: 25,
          deduction: 25,
          nodeCount: 0,
          displayValue: "12.3 초",
          kwcag: null,
        },
        {
          id: "first-contentful-paint",
          title: "First Contentful Paint",
          score: 0.26,
          scoreDisplayMode: "numeric",
          weight: 10,
          deduction: 7.4,
          nodeCount: 0,
          displayValue: "3.9 초",
          kwcag: null,
        },
        {
          id: "speed-index",
          title: "Speed Index",
          score: 0.29,
          scoreDisplayMode: "numeric",
          weight: 10,
          deduction: 7.1,
          nodeCount: 0,
          displayValue: "7.3 초",
          kwcag: null,
        },
        {
          id: "total-blocking-time",
          title: "Total Blocking Time",
          score: 0.86,
          scoreDisplayMode: "numeric",
          weight: 30,
          deduction: 4.2,
          nodeCount: 0,
          displayValue: "240 밀리초",
          kwcag: null,
        },
      ],
      suggestions: [
        {
          id: "cache-insight",
          title: "효율적인 캐시 수명 사용",
          score: 0.5,
          scoreDisplayMode: "metricSavings",
          nodeCount: 0,
          displayValue: "예상 절감 용량: 687KiB",
          kwcag: null,
        },
        {
          id: "forced-reflow-insight",
          title: "강제 실행된 리플로우",
          score: 0,
          scoreDisplayMode: "numeric",
          nodeCount: 0,
          displayValue: null,
          kwcag: null,
        },
        {
          id: "render-blocking-insight",
          title: "렌더링 차단 요청",
          score: 0,
          scoreDisplayMode: "metricSavings",
          nodeCount: 0,
          displayValue: "예상 절감 시간: 1,890밀리초",
          kwcag: null,
        },
      ],
      metrics: [
        {
          id: "first-contentful-paint",
          title: "First Contentful Paint",
          numericValue: 3870.644,
          numericUnit: "millisecond",
          displayValue: "3.9 초",
          score: 0.26,
        },
        {
          id: "largest-contentful-paint",
          title: "Largest Contentful Paint",
          numericValue: 12345.5788,
          numericUnit: "millisecond",
          displayValue: "12.3 초",
          score: 0,
        },
        {
          id: "total-blocking-time",
          title: "Total Blocking Time",
          numericValue: 235.5,
          numericUnit: "millisecond",
          displayValue: "240 밀리초",
          score: 0.86,
        },
        {
          id: "cumulative-layout-shift",
          title: "Cumulative Layout Shift",
          numericValue: 0,
          numericUnit: "unitless",
          displayValue: "0",
          score: 1,
        },
        {
          id: "speed-index",
          title: "Speed Index",
          numericValue: 7265.9565,
          numericUnit: "millisecond",
          displayValue: "7.3 초",
          score: 0.29,
        },
      ],
    },
  ],
  kwcag: COMPLETED_KWCAG,
  error: null,
};

export const LINK_NAME_DETAIL: LighthouseAudit = {
  id: "link-name",
  title: "링크의 이름 제공",
  description:
    "인식하기 쉽고, 고유하고, 초점을 맞추기 쉬운 링크 텍스트(및 이미지가 링크로 사용되는 경우 이미지의 대체 텍스트)를 사용하면 스크린 리더 사용자의 탐색 환경을 개선할 수 있습니다. [링크 접근성을 높이는 방법 알아보기](https://dequeuniversity.com/rules/axe/4.14/link-name)",
  score: 0,
  scoreDisplayMode: "binary",
  displayValue: null,
  nodes: [
    {
      selector: "div.chf_feed_card > div.chf_feed_wrap > div.chf_feed_thumb > a.chf_link_thumb",
      snippet:
        '<a href="https://m.naver.com/shorts/?mediaId=31999B29B81F9DB054EC2C15FDCBE3727E87&amp;s…" class="chf_link_thumb MM_CONTENT_LINK MM_nlog_contents _MM_homefeed_replay" target="_blank" data-clk="feedsncon" data-gdid="31999B29B81F9DB054EC2C15FDCBE3727E87" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;31999B29B81F9DB054EC2C15FDCBE372…" data-video-launch="VIEWER_SHORT_FORM" data-video-cid="31999B29B81F9DB054EC2C15FDCBE3727E87" data-video-rec-type="AIRS" data-video-service-type="CLIP" …>',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_card > div.chf_feed_wrap > div.chf_feed_thumb > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_card > div.chf_feed_wrap > div.chf_feed_thumb > a.chf_link_thumb",
      snippet:
        '<a href="https://m.naver.com/shorts/?mediaId=F52DA46ED097AFF4A327400AB2C04A485991&amp;s…" class="chf_link_thumb MM_CONTENT_LINK MM_nlog_contents _MM_homefeed_replay" target="_blank" data-clk="feedsncon" data-gdid="F52DA46ED097AFF4A327400AB2C04A485991" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;F52DA46ED097AFF4A327400AB2C04A48…" data-video-launch="VIEWER_SHORT_FORM" data-video-cid="F52DA46ED097AFF4A327400AB2C04A485991" data-video-rec-type="AIRS" data-video-service-type="CLIP" …>',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_card > div.chf_feed_wrap > div.chf_feed_thumb > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
      snippet:
        '<a href="https://in.naver.com/ailee__k/contents/internal/1025675088460640" class="chf_link_thumb MM_nlog_contents _MM_homefeed_replay MM_CONTENT_LINK type_s…" target="_blank" data-clk="feedsncon" data-gdid="90000003_000000000000003445BDF2D3" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;224508375763&quot;,&quot;content_id_origin…">',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
      snippet:
        '<a href="https://in.naver.com/ailee__k/contents/internal/1025675088460640" class="chf_link_thumb MM_nlog_contents _MM_homefeed_replay MM_CONTENT_LINK type_s…" target="_blank" data-clk="feedsncon" data-gdid="90000003_000000000000003445BDF2D3" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-noimp="true" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;224508375763&quot;,&quot;content_id_origin…">',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
      snippet:
        '<a href="https://in.naver.com/ailee__k/contents/internal/1025675088460640" class="chf_link_thumb MM_nlog_contents _MM_homefeed_replay MM_CONTENT_LINK type_s…" target="_blank" data-clk="feedsncon" data-gdid="90000003_000000000000003445BDF2D3" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-noimp="true" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;224508375763&quot;,&quot;content_id_origin…">',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
      snippet:
        '<a href="https://in.naver.com/ailee__k/contents/internal/1025675088460640" class="chf_link_thumb MM_nlog_contents _MM_homefeed_replay MM_CONTENT_LINK type_s…" target="_blank" data-clk="feedsncon" data-gdid="90000003_000000000000003445BDF2D3" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-noimp="true" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;224508375763&quot;,&quot;content_id_origin…">',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
      snippet:
        '<a href="https://in.naver.com/ailee__k/contents/internal/1025675088460640" class="chf_link_thumb MM_nlog_contents _MM_homefeed_replay MM_CONTENT_LINK type_s…" target="_blank" data-clk="feedsncon" data-gdid="90000003_000000000000003445BDF2D3" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-noimp="true" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;224508375763&quot;,&quot;content_id_origin…">',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_card > div.chf_feed_wrap > div.chf_feed_thumb > a.chf_link_thumb",
      snippet:
        '<a href="https://m.naver.com/shorts/?mediaId=DA2F1B2F547491EC62E57E48F7778B839E76&amp;s…" class="chf_link_thumb MM_CONTENT_LINK MM_nlog_contents _MM_homefeed_replay" target="_blank" data-clk="feedsncon" data-gdid="DA2F1B2F547491EC62E57E48F7778B839E76" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;DA2F1B2F547491EC62E57E48F7778B83…" data-video-launch="VIEWER_SHORT_FORM" data-video-cid="DA2F1B2F547491EC62E57E48F7778B839E76" data-video-rec-type="AIRS" data-video-service-type="CLIP" …>',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_card > div.chf_feed_wrap > div.chf_feed_thumb > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
      snippet:
        '<a href="https://m.blog.naver.com/madebaseball/224510362533" class="chf_link_thumb MM_nlog_contents _MM_homefeed_replay MM_CONTENT_LINK type_s…" target="_blank" data-clk="feedsncon" data-gdid="90000003_000000000000003445DC43A5" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;224510362533&quot;,&quot;content_id_origin…">',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
      snippet:
        '<a href="https://m.blog.naver.com/madebaseball/224510362533" class="chf_link_thumb MM_nlog_contents _MM_homefeed_replay MM_CONTENT_LINK type_s…" target="_blank" data-clk="feedsncon" data-gdid="90000003_000000000000003445DC43A5" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-noimp="true" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;224510362533&quot;,&quot;content_id_origin…">',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
      snippet:
        '<a href="https://m.blog.naver.com/madebaseball/224510362533" class="chf_link_thumb MM_nlog_contents _MM_homefeed_replay MM_CONTENT_LINK type_s…" target="_blank" data-clk="feedsncon" data-gdid="90000003_000000000000003445DC43A5" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-noimp="true" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;224510362533&quot;,&quot;content_id_origin…">',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
    },
    {
      selector: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
      snippet:
        '<a href="https://m.blog.naver.com/madebaseball/224510362533" class="chf_link_thumb MM_nlog_contents _MM_homefeed_replay MM_CONTENT_LINK type_s…" target="_blank" data-clk="feedsncon" data-gdid="90000003_000000000000003445DC43A5" data-clk-disabled="true" data-nlog-area="homefeed.single_normal.item" data-nlog-noimp="true" data-nlog-params="{&quot;template&quot;:&quot;single_normal&quot;,&quot;content_id&quot;:&quot;224510362533&quot;,&quot;content_id_origin…">',
      explanation:
        "Fix all of the following:\n  Element is in tab order and does not have accessible text\n\nFix any of the following:\n  Element does not have text that is visible to screen readers\n  aria-label attribute does not exist or is empty\n  aria-labelledby attribute does not exist, references elements that do not exist or references elements that are empty\n  Element has no title attribute",
      nodeLabel: "div.chf_feed_thumb > div.comp_snap_list > div.comp_snap_item > a.chf_link_thumb",
    },
  ],
  tables: [],
  contributors: null,
  kwcag: {
    items: [
      { id: "6.4.3", relation: "VIOLATION" },
      { id: "5.1.1", relation: "VIOLATION" },
    ],
    unmappedReason: null,
  },
};

export const RENDER_BLOCKING_DETAIL: LighthouseAudit = {
  id: "render-blocking-insight",
  title: "렌더링 차단 요청",
  description:
    "요청으로 인해 페이지의 초기 렌더링이 차단되어 LCP가 지연될 수 있습니다. [지연 또는 인라인 처리](https://developer.chrome.com/docs/performance/insights/render-blocking)하면 이러한 네트워크 요청이 주요 경로에서 벗어날 수 있습니다.",
  score: 0,
  scoreDisplayMode: "metricSavings",
  displayValue: "예상 절감 시간: 1,890밀리초",
  nodes: [],
  tables: [
    {
      headings: [
        {
          key: "url",
          label: "URL",
          valueType: "url",
        },
        {
          key: "totalBytes",
          label: "전송 크기",
          valueType: "bytes",
        },
        {
          key: "wastedMs",
          label: "시간",
          valueType: "timespanMs",
        },
      ],
      rows: [
        [
          {
            type: "url",
            text: "https://mm.pstatic.net/css/ncache/build/w_new.95560fac.css",
            number: null,
          },
          {
            type: "bytes",
            text: null,
            number: 181554,
          },
          {
            type: "timespanMs",
            text: null,
            number: 1819,
          },
        ],
        [
          {
            type: "url",
            text: "https://mm.pstatic.net/css/build/main.30e3e36a.css",
            number: null,
          },
          {
            type: "bytes",
            text: null,
            number: 5826,
          },
          {
            type: null,
            text: null,
            number: null,
          },
        ],
        [
          {
            type: "url",
            text: "https://mm.pstatic.net/css/build/vendors.b00a8a5a.css",
            number: null,
          },
          {
            type: "bytes",
            text: null,
            number: 18639,
          },
          {
            type: null,
            text: null,
            number: null,
          },
        ],
        [
          {
            type: "url",
            text: "https://mm.pstatic.net/js/build/index_head.bcbf1962.js",
            number: null,
          },
          {
            type: "bytes",
            text: null,
            number: 26664,
          },
          {
            type: "timespanMs",
            text: null,
            number: 165,
          },
        ],
      ],
    },
  ],
  contributors: null,
  kwcag: null,
};

export const LCP_DETAIL: LighthouseAudit = {
  id: "largest-contentful-paint",
  title: "Largest Contentful Paint",
  description:
    "최대 콘텐츠 렌더링 시간은 최대 텍스트 또는 이미지가 표시되는 시간을 나타냅니다. [최대 콘텐츠 렌더링 시간 측정항목 자세히 알아보기](https://developer.chrome.com/docs/lighthouse/performance/lighthouse-largest-contentful-paint/)",
  score: 0,
  scoreDisplayMode: "numeric",
  displayValue: "12.3 초",
  nodes: [],
  tables: [],
  contributors: {
    acronym: "LCP",
    recorded: true,
    audits: [
      {
        id: "image-delivery-insight",
        title: "이미지 전송 개선",
        score: 0,
        scoreDisplayMode: "metricSavings",
        savings: 8650,
        displayValue: "예상 절감 용량: 4,026KiB",
      },
      {
        id: "unused-css-rules",
        title: "사용하지 않는 CSS 줄이기",
        score: 0,
        scoreDisplayMode: "metricSavings",
        savings: 650,
        displayValue: "예상 절감 용량: 139KiB",
      },
      {
        id: "legacy-javascript-insight",
        title: "레거시 JavaScript",
        score: 0,
        scoreDisplayMode: "metricSavings",
        savings: 150,
        displayValue: "예상 절감 용량: 151KiB",
      },
      {
        id: "render-blocking-insight",
        title: "렌더링 차단 요청",
        score: 0,
        scoreDisplayMode: "metricSavings",
        savings: 0,
        displayValue: "예상 절감 시간: 1,860밀리초",
      },
      {
        id: "lcp-breakdown-insight",
        title: "LCP 분석",
        score: 1,
        scoreDisplayMode: "informative",
        savings: 0,
        displayValue: null,
      },
    ],
  },
  kwcag: null,
};

export const SPEED_INDEX_DETAIL: LighthouseAudit = {
  id: "speed-index",
  title: "Speed Index",
  description:
    "Speed Index는 페이지 콘텐츠가 얼마나 빨리 표시되는지 보여줍니다. [Speed Index 측정항목에 관해 자세히 알아보기](https://developer.chrome.com/docs/lighthouse/performance/speed-index/)",
  score: 0.29,
  scoreDisplayMode: "numeric",
  displayValue: "7.3 초",
  nodes: [],
  tables: [],
  // Lighthouse는 Speed Index에 metricSavings 키를 두지 않는다
  contributors: { acronym: "SI", recorded: true, audits: [] },
  kwcag: null,
};

export const LCP_BREAKDOWN_DETAIL: LighthouseAudit = {
  id: "lcp-breakdown-insight",
  title: "LCP 분석",
  description:
    "각 [하위 파트에는 해당 파트에 맞는 개선 전략이 있습니다](https://developer.chrome.com/docs/performance/insights/lcp-breakdown). 이상적으로는 대부분의 LCP 시간이 지연이 아닌 리소스 로드에 소요되어야 합니다.",
  score: 1,
  scoreDisplayMode: "informative",
  displayValue: null,
  nodes: [
    {
      selector: "div.sch_logo_bg > a.sb_top_area > picture.sb_img_wrap > img.sb_img",
      snippet:
        '<img src="https://mml.pstatic.net/www/mobile/edit/20261210_1095/upload_1796900297048…" srcset="https://mml.pstatic.net/www/mobile/edit/20261210_1095/upload_1796900297048…" width="568" alt="국제 산의 날_블루" class="sb_img">',
      explanation: null,
      nodeLabel: "국제 산의 날_블루",
    },
  ],
  tables: [
    {
      headings: [
        { key: "label", label: "하위 파트", valueType: "text" },
        { key: "duration", label: "시간", valueType: "ms" },
      ],
      rows: [
        [
          { type: "text", text: "첫 바이트까지의 시간", number: null },
          { type: "ms", text: null, number: 142.8290000152588 },
        ],
        [
          { type: "text", text: "리소스 로드 지연", number: null },
          { type: "ms", text: null, number: 50.38999998474121 },
        ],
        [
          { type: "text", text: "리소스 로드 시간", number: null },
          { type: "ms", text: null, number: 413.53 },
        ],
        [
          { type: "text", text: "요소 렌더링 지연", number: null },
          { type: "ms", text: null, number: 337.276 },
        ],
      ],
    },
  ],
  contributors: null,
  kwcag: null,
};
