package com.lighttrace.api.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.lighttrace.api.audit.service.AuditDetail.CategoryReport;
import com.lighttrace.api.audit.service.AuditDetail.Deduction;
import com.lighttrace.api.audit.service.AuditDetail.Metric;
import com.lighttrace.api.audit.service.AuditDetail.Suggestion;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Cell;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Contributor;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Heading;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.MetricContributors;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Node;
import com.lighttrace.api.audit.service.KwcagResult.ItemRef;
import com.lighttrace.api.audit.service.KwcagResult.Link;
import com.lighttrace.api.kwcag.KwcagCatalog;
import com.lighttrace.api.kwcag.KwcagCatalog.Relation;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class LhrReportTests {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final KwcagCatalog CATALOG = KwcagCatalog.load(JSON);

	private static final String A11Y_LHR = """
			{
			  "lighthouseVersion": "13.7.0",
			  "categories": {
			    "accessibility": {
			      "id": "accessibility", "title": "접근성", "score": 0.29,
			      "auditRefs": [
			        { "id": "html-has-lang", "weight": 7, "group": "a11y-language" },
			        { "id": "color-contrast", "weight": 7, "group": "a11y-color-contrast" },
			        { "id": "image-alt", "weight": 10, "group": "a11y-names-labels" },
			        { "id": "button-name", "weight": 0, "group": "a11y-names-labels" },
			        { "id": "tabindex", "weight": 0 }
			      ]
			    }
			  },
			  "audits": {
			    "html-has-lang": { "id": "html-has-lang", "title": "lang 있음", "score": 1, "scoreDisplayMode": "binary" },
			    "color-contrast": { "id": "color-contrast", "title": "대비 부족", "score": 0, "scoreDisplayMode": "binary",
			      "details": { "type": "table", "headings": [{ "key": "node", "valueType": "node" }],
			        "items": [{ "node": { "type": "node", "selector": "p" } }] } },
			    "image-alt": { "id": "image-alt", "title": "alt 없음", "score": 0, "scoreDisplayMode": "binary",
			      "details": { "type": "table", "headings": [{ "key": "node", "valueType": "node" }],
			        "items": [{ "node": { "type": "node", "selector": "img.a" } },
			                  { "node": { "type": "node", "selector": "img.b" } }] } },
			    "button-name": { "id": "button-name", "title": "버튼", "score": null, "scoreDisplayMode": "notApplicable" },
			    "tabindex": { "id": "tabindex", "title": "tabindex", "score": null, "scoreDisplayMode": "manual" }
			  }
			}
			""";

	private static final String PERFORMANCE_LHR = """
			{
			  "categories": {
			    "performance": {
			      "id": "performance", "title": "성능", "score": null,
			      "auditRefs": [
			        { "id": "first-contentful-paint", "weight": 10, "group": "metrics" },
			        { "id": "largest-contentful-paint", "weight": 25, "group": "metrics" },
			        { "id": "total-blocking-time", "weight": 30, "group": "metrics" },
			        { "id": "cumulative-layout-shift", "weight": 25, "group": "metrics" },
			        { "id": "speed-index", "weight": 10, "group": "metrics" },
			        { "id": "image-delivery-insight", "weight": 0, "group": "insights" },
			        { "id": "dom-size-insight", "weight": 0, "group": "insights" },
			        { "id": "screenshot-thumbnails", "weight": 0, "group": "hidden" },
			        { "id": "main-thread-tasks", "weight": 0, "group": "hidden" }
			      ]
			    }
			  },
			  "audits": {
			    "first-contentful-paint": { "title": "FCP", "score": 0.5, "scoreDisplayMode": "numeric",
			      "numericValue": 3000.5, "numericUnit": "millisecond", "displayValue": "3.0초" },
			    "largest-contentful-paint": { "title": "LCP", "score": 0.8, "scoreDisplayMode": "numeric",
			      "numericValue": 2400, "numericUnit": "millisecond", "displayValue": "2.4초" },
			    "total-blocking-time": { "title": "TBT", "score": null, "scoreDisplayMode": "error" },
			    "cumulative-layout-shift": { "title": "CLS", "score": 1, "scoreDisplayMode": "numeric",
			      "numericValue": 0, "numericUnit": "unitless", "displayValue": "0" },
			    "speed-index": { "title": "SI", "score": 1, "scoreDisplayMode": "numeric",
			      "numericValue": 900, "numericUnit": "millisecond", "displayValue": "0.9초" },
			    "image-delivery-insight": { "title": "이미지 전송 개선", "score": 0, "scoreDisplayMode": "metricSavings",
			      "displayValue": "예상 절감 120KiB" },
			    "dom-size-insight": { "title": "DOM 크기", "score": 1, "scoreDisplayMode": "metricSavings" },
			    "screenshot-thumbnails": { "title": "스크린샷", "score": null, "scoreDisplayMode": "informative" },
			    "main-thread-tasks": { "title": "작업", "score": 0.5, "scoreDisplayMode": "numeric" }
			  }
			}
			""";

	@Test
	void accessibilityDeductionsAreWeightedShareOfMissingScore() {
		JsonNode lhr = JSON.readTree(A11Y_LHR);

		assertThat(LhrReport.lighthouseVersion(lhr)).isEqualTo("13.7.0");
		List<CategoryReport> categories = LhrReport.categories(lhr, CATALOG);
		assertThat(categories).hasSize(1);
		CategoryReport a11y = categories.getFirst();
		assertThat(a11y.id()).isEqualTo("accessibility");
		assertThat(a11y.title()).isEqualTo("접근성");
		assertThat(a11y.score()).isEqualTo(0.29);
		assertThat(a11y.passedCount()).isEqualTo(1);
		assertThat(a11y.suggestions()).isEmpty();
		assertThat(a11y.metrics()).isEmpty();

		// 가중치 합계 24 (notApplicable·manual은 Lighthouse가 weight를 0으로 바꿔 둔다). 감점이 큰 순
		assertThat(a11y.deductions()).extracting(Deduction::id).containsExactly("image-alt", "color-contrast");
		Deduction imageAlt = a11y.deductions().getFirst();
		assertThat(imageAlt.deduction()).isCloseTo(100.0 * 10 / 24, within(1e-9));
		assertThat(imageAlt.weight()).isEqualTo(10);
		assertThat(imageAlt.score()).isEqualTo(0.0);
		assertThat(imageAlt.nodeCount()).isEqualTo(2);
		assertThat(a11y.deductions().get(1).deduction()).isCloseTo(100.0 * 7 / 24, within(1e-9));

		// 접근성 audit은 KWCAG 매핑에 직접 쓴 제목과 이어진 검사항목을 쓴다
		assertThat(imageAlt.title()).isEqualTo("이미지의 대체 텍스트(`alt`) 제공");
		assertThat(imageAlt.kwcag()).isEqualTo(new Link(List.of(new ItemRef("5.1.1", Relation.VIOLATION)), null));

		// 감점 합계와 점수를 더하면 100 (Lighthouse가 점수를 소수 둘째 자리로 반올림한 만큼만 어긋난다)
		double total = a11y.deductions().stream().mapToDouble(Deduction::deduction).sum();
		assertThat(total + a11y.score() * 100).isCloseTo(100, within(0.5));
	}

	@Test
	void performanceSplitsDeductionsSuggestionsAndMetrics() {
		CategoryReport performance = LhrReport.categories(JSON.readTree(PERFORMANCE_LHR), CATALOG).getFirst();

		assertThat(performance.score()).isNull();
		assertThat(performance.passedCount()).isEqualTo(2);
		// 점수를 내지 못한 audit은 감점 null로 맨 뒤
		assertThat(performance.deductions()).extracting(Deduction::id)
			.containsExactly("first-contentful-paint", "largest-contentful-paint", "total-blocking-time");
		assertThat(performance.deductions().get(0).deduction()).isCloseTo(5.0, within(1e-9));
		assertThat(performance.deductions().get(1).deduction()).isCloseTo(5.0, within(1e-9));
		assertThat(performance.deductions().get(2).deduction()).isNull();
		assertThat(performance.deductions().get(2).scoreDisplayMode()).isEqualTo("error");
		assertThat(performance.deductions().getFirst().displayValue()).isEqualTo("3.0초");

		// 가중치 0이고 통과하지 못한 audit만, hidden 그룹은 빼고
		assertThat(performance.suggestions())
			.containsExactly(new Suggestion("image-delivery-insight", "이미지 전송 개선", 0.0, "metricSavings", 0,
					"예상 절감 120KiB", null));
		// 성능 audit은 Lighthouse 제목 그대로이고 KWCAG 검사항목이 없다
		assertThat(performance.deductions()).allSatisfy(d -> assertThat(d.kwcag()).isNull());
		assertThat(performance.deductions().getFirst().title()).isEqualTo("FCP");

		assertThat(performance.metrics()).extracting(Metric::id)
			.containsExactly("first-contentful-paint", "largest-contentful-paint", "total-blocking-time",
					"cumulative-layout-shift", "speed-index");
		assertThat(performance.metrics().getFirst())
			.isEqualTo(new Metric("first-contentful-paint", "FCP", 3000.5, "millisecond", "3.0초", 0.5));
		assertThat(performance.metrics().get(2).numericValue()).isNull();
	}

	@Test
	void categoriesAreOrderedAccessibilityFirstRegardlessOfStoredKeyOrder() {
		// jsonb는 객체 키를 길이순으로 정렬해 저장하므로 performance가 accessibility보다 먼저 온다
		JsonNode lhr = JSON.readTree("""
				{ "categories": {
				    "seo": { "id": "seo", "score": 1, "auditRefs": [] },
				    "performance": { "id": "performance", "score": 1, "auditRefs": [] },
				    "best-practices": { "id": "best-practices", "score": 1, "auditRefs": [] },
				    "accessibility": { "id": "accessibility", "score": 1, "auditRefs": [] } },
				  "audits": {} }
				""");

		assertThat(LhrReport.categories(lhr, CATALOG)).extracting(CategoryReport::id)
			.containsExactly("accessibility", "performance", "best-practices", "seo");
	}

	@Test
	void lhrWithoutCategoriesHasNoReports() {
		assertThat(LhrReport.categories(JSON.readTree("{\"audits\": {}}"), CATALOG)).isEmpty();
	}

	@Test
	void accessibilityAuditDetailListsNodesWithoutTable() {
		JsonNode audit = JSON.readTree("""
				{ "id": "image-alt", "title": "alt 없음", "description": "대체 텍스트를 넣으세요. [자세히](https://example.com)",
				  "score": 0, "scoreDisplayMode": "binary",
				  "details": { "type": "table",
				    "headings": [{ "key": "node", "valueType": "node", "subItemsHeading": { "key": "relatedNode", "valueType": "node" } }],
				    "items": [
				      { "node": { "type": "node", "selector": "body > img", "snippet": "<img src=\\"a.png\\">",
				          "explanation": "Fix any of the following: Element does not have an alt attribute", "nodeLabel": "img" },
				        "subItems": { "type": "subitems", "items": [{ "relatedNode": { "type": "node", "selector": "div" } }] } },
				      { "node": { "type": "node", "selector": "main img" } }
				    ] } }
				""");

		LighthouseAuditDetail detail = LhrReport.lighthouseAudit(audit);

		assertThat(detail.id()).isEqualTo("image-alt");
		assertThat(detail.description()).startsWith("대체 텍스트를 넣으세요.");
		assertThat(detail.nodes()).containsExactly(
				new Node("body > img", "<img src=\"a.png\">",
						"Fix any of the following: Element does not have an alt attribute", "img"),
				new Node("main img", null, null, null));
		assertThat(detail.tables()).isEmpty();
	}

	@Test
	void performanceAuditDetailNormalizesTablesInsideLists() {
		JsonNode audit = JSON.readTree("""
				{ "id": "lcp-breakdown-insight", "title": "LCP 분석", "score": 0, "scoreDisplayMode": "metricSavings",
				  "details": { "type": "list", "items": [
				    { "type": "table",
				      "headings": [{ "key": "label", "valueType": "text", "label": "단계" },
				                   { "key": "duration", "valueType": "ms", "label": "시간" }],
				      "items": [{ "label": "TTFB", "duration": 120.5 }, { "label": { "type": "text", "value": "지연" } }] },
				    { "type": "list-section", "title": "LCP 요소", "value": { "type": "table",
				      "headings": [{ "key": "node", "valueType": "node", "label": "요소" },
				                   { "key": "url", "valueType": "url", "label": "주소" },
				                   { "key": "size", "valueType": "bytes", "label": "크기" },
				                   { "key": null, "valueType": "text", "label": "" }],
				      "items": [{ "node": { "type": "node", "selector": "img.hero", "nodeLabel": "히어로" },
				                  "url": "https://example.com/hero.jpg",
				                  "size": { "type": "numeric", "value": 2048, "granularity": 1 } }] } },
				    { "type": "node", "selector": "img.lcp", "snippet": "<img class='lcp'>" }
				  ] } }
				""");

		LighthouseAuditDetail detail = LhrReport.lighthouseAudit(audit);

		// 표 안의 요소와, list 안에 표와 나란히 놓인 요소(lcp-breakdown-insight의 LCP 요소)를 순서대로 모은다
		assertThat(detail.nodes()).containsExactly(new Node("img.hero", null, null, "히어로"),
				new Node("img.lcp", "<img class='lcp'>", null, null));
		assertThat(detail.contributors()).isNull();
		assertThat(detail.tables()).hasSize(2);
		assertThat(detail.tables().getFirst().headings())
			.containsExactly(new Heading("label", "단계", "text"), new Heading("duration", "시간", "ms"));
		assertThat(detail.tables().getFirst().rows()).containsExactly(
				List.of(new Cell("text", "TTFB", null), new Cell("ms", null, 120.5)),
				List.of(new Cell("text", "지연", null), Cell.EMPTY));
		assertThat(detail.tables().get(1).rows()).containsExactly(List.of(new Cell("node", "히어로", null),
				new Cell("url", "https://example.com/hero.jpg", null), new Cell("numeric", null, 2048.0), Cell.EMPTY));
	}

	/** 성능 auditRefs와 audit 요약. AuditLhrRepository.findLighthouseAudit의 metricContext와 같은 모양 */
	private static final String METRIC_CONTEXT = """
			{ "auditRefs": [
			    { "id": "first-contentful-paint", "weight": 10, "group": "metrics", "acronym": "FCP" },
			    { "id": "largest-contentful-paint", "weight": 25, "group": "metrics", "acronym": "LCP" },
			    { "id": "render-blocking-insight", "weight": 0, "group": "insights" },
			    { "id": "image-delivery-insight", "weight": 0, "group": "insights" },
			    { "id": "lcp-breakdown-insight", "weight": 0, "group": "insights" },
			    { "id": "cache-insight", "weight": 0, "group": "insights" },
			    { "id": "modern-http-insight", "weight": 0, "group": "insights" },
			    { "id": "unused-css-rules", "weight": 0, "group": "diagnostics" },
			    { "id": "redirects", "weight": 0, "group": "hidden" }
			  ],
			  "audits": {
			    "first-contentful-paint": { "id": "first-contentful-paint", "score": 0.26, "scoreDisplayMode": "numeric" },
			    "largest-contentful-paint": { "id": "largest-contentful-paint", "score": 0, "scoreDisplayMode": "numeric" },
			    "render-blocking-insight": { "title": "렌더링 차단 요청", "score": 0, "scoreDisplayMode": "metricSavings",
			      "displayValue": "예상 절감 1,850ms", "metricSavings": { "FCP": 1850, "LCP": 0 } },
			    "image-delivery-insight": { "title": "이미지 전송 개선", "score": 0, "scoreDisplayMode": "metricSavings",
			      "metricSavings": { "FCP": 0, "LCP": 8650 } },
			    "lcp-breakdown-insight": { "title": "LCP 분석", "score": 1, "scoreDisplayMode": "informative",
			      "metricSavings": { "LCP": 0 } },
			    "cache-insight": { "title": "캐시", "score": 0.5, "scoreDisplayMode": "metricSavings",
			      "metricSavings": { "FCP": 0, "LCP": 0 } },
			    "modern-http-insight": { "title": "최신 HTTP", "score": 1, "scoreDisplayMode": "metricSavings",
			      "metricSavings": { "FCP": 0, "LCP": 0 } },
			    "unused-css-rules": { "title": "사용하지 않는 CSS", "score": 0, "scoreDisplayMode": "metricSavings",
			      "metricSavings": { "FCP": 650, "LCP": 650 } },
			    "redirects": { "title": "리디렉션", "score": 0, "scoreDisplayMode": "metricSavings",
			      "metricSavings": { "FCP": 800, "LCP": 800 } }
			  } }
			""";

	@Test
	void metricContributorsFollowLighthouseMetricFilterSortedBySavings() {
		MetricContributors lcp = LhrReport.contributors("largest-contentful-paint", JSON.readTree(METRIC_CONTEXT));

		assertThat(lcp.acronym()).isEqualTo("LCP");
		assertThat(lcp.recorded()).isTrue();
		// 통과한 것(modern-http-insight)과 hidden 그룹(redirects)은 빼고, informative(lcp-breakdown-insight)와 절감량 0은 넣는다.
		// 절감량이 큰 순, 같으면 점수가 낮은 순(Lighthouse는 informative 점수를 1로 둔다)
		assertThat(lcp.audits()).extracting(Contributor::id)
			.containsExactly("image-delivery-insight", "unused-css-rules", "render-blocking-insight", "cache-insight",
					"lcp-breakdown-insight");
		assertThat(lcp.audits().getFirst())
			.isEqualTo(new Contributor("image-delivery-insight", "이미지 전송 개선", 0.0, "metricSavings", 8650, null));

		MetricContributors fcp = LhrReport.contributors("first-contentful-paint", JSON.readTree(METRIC_CONTEXT));
		assertThat(fcp.audits()).extracting(Contributor::id)
			.containsExactly("render-blocking-insight", "unused-css-rules", "image-delivery-insight", "cache-insight");
	}

	@Test
	void metricContributorsAreNotRecordedForAuditsStoredWithoutSavings() {
		String withoutSavings = METRIC_CONTEXT.replaceAll(",\\s*\"metricSavings\": \\{[^}]*\\}", "");

		MetricContributors lcp = LhrReport.contributors("largest-contentful-paint", JSON.readTree(withoutSavings));

		assertThat(lcp).isEqualTo(new MetricContributors("LCP", false, List.of()));
	}

	@Test
	void nonMetricAuditHasNoContributors() {
		assertThat(LhrReport.contributors("render-blocking-insight", JSON.readTree(METRIC_CONTEXT))).isNull();
		assertThat(LhrReport.lighthouseAudit(JSON.readTree("{ \"id\": \"first-contentful-paint\" }")).contributors())
			.isNull();
	}

	@Test
	void nodeIsPickedInHeadingOrderNotObjectKeyOrder() {
		// 행 객체의 키 순서는 jsonb에서 바뀌므로, 요소가 둘인 행에서는 headings 열 순서로 첫 요소를 고른다
		JsonNode details = JSON.readTree("""
				{ "type": "table",
				  "headings": [{ "key": "node", "valueType": "node" }, { "key": "relatedNode", "valueType": "node" }],
				  "items": [
				    { "relatedNode": { "type": "node", "selector": "div.related" },
				      "node": { "type": "node", "selector": "img.main" } },
				    { "other": { "type": "node", "selector": "span.fallback" } }
				  ] }
				""");

		assertThat(LhrReport.nodes(details)).extracting(Node::selector).containsExactly("img.main", "span.fallback");
	}

	@Test
	void tableCellsAreNormalizedByValueType() {
		JsonNode audit = JSON.readTree("""
				{ "id": "third-parties-insight", "title": "서드 파티", "score": 0.5, "scoreDisplayMode": "metricSavings",
				  "details": { "type": "opportunity",
				    "headings": [
				      { "key": "entity", "valueType": "text", "label": "서드 파티" },
				      { "key": "url", "valueType": "url", "label": "주소" },
				      { "key": "source", "valueType": "source-location", "label": "위치" },
				      { "key": "code", "valueType": "code", "label": "코드" },
				      { "key": "cached", "valueType": "text", "label": "캐시" },
				      { "key": "transferSize", "valueType": "bytes", "label": "크기" },
				      { "key": "blockingTime", "valueType": "ms", "label": "차단 시간" }
				    ],
				    "items": [
				      { "entity": { "type": "link", "text": "Google Tag Manager", "url": "https://tagmanager.google.com/" },
				        "url": { "type": "url", "value": "https://www.googletagmanager.com/gtm.js" },
				        "source": { "type": "source-location", "url": "https://example.com/app.js", "urlProvider": "network",
				          "line": 10, "column": 4 },
				        "code": { "type": "code", "value": "document.write()" },
				        "cached": false,
				        "transferSize": 102400,
				        "blockingTime": { "type": "ms", "value": 35.5 } },
				      { "entity": { "type": "link", "text": "", "url": "https://cdn.example.com/" },
				        "url": "https://cdn.example.com/lib.js",
				        "cached": true }
				    ] } }
				""");

		LighthouseAuditDetail detail = LhrReport.lighthouseAudit(audit);

		assertThat(detail.nodes()).isEmpty();
		assertThat(detail.tables()).singleElement().satisfies(table -> {
			assertThat(table.headings()).extracting(Heading::valueType)
				.containsExactly("text", "url", "source-location", "code", "text", "bytes", "ms");
			assertThat(table.rows()).containsExactly(
					List.of(new Cell("link", "Google Tag Manager", null),
							new Cell("url", "https://www.googletagmanager.com/gtm.js", null),
							new Cell("source-location", "https://example.com/app.js", null),
							new Cell("code", "document.write()", null), new Cell("text", "false", null),
							new Cell("bytes", null, 102400.0), new Cell("ms", null, 35.5)),
					// link의 text가 비어 있으면 url을 보여 준다
					List.of(new Cell("link", "https://cdn.example.com/", null),
							new Cell("url", "https://cdn.example.com/lib.js", null), Cell.EMPTY, Cell.EMPTY,
							new Cell("text", "true", null), Cell.EMPTY, Cell.EMPTY));
		});
	}

	@Test
	void auditWithoutDetailsHasNoNodesOrTables() {
		LighthouseAuditDetail detail = LhrReport
			.lighthouseAudit(JSON.readTree("{ \"id\": \"html-has-lang\", \"title\": \"lang\", \"score\": 1 }"));

		assertThat(detail.nodes()).isEmpty();
		assertThat(detail.tables()).isEmpty();
		assertThat(detail.scoreDisplayMode()).isNull();
	}

}
