package com.lighttrace.api.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.lighttrace.api.audit.service.AuditDetail.CategoryReport;
import com.lighttrace.api.audit.service.AuditDetail.Deduction;
import com.lighttrace.api.audit.service.KwcagResult.AuditOutcome;
import com.lighttrace.api.audit.service.KwcagResult.Item;
import com.lighttrace.api.audit.service.KwcagResult.ItemStatus;
import com.lighttrace.api.audit.service.KwcagResult.LinkedAudit;
import com.lighttrace.api.audit.service.KwcagResult.UnmappedAudit;
import com.lighttrace.api.audit.service.KwcagResult.UnmappedReason;
import com.lighttrace.api.kwcag.KwcagCatalog;
import com.lighttrace.api.kwcag.KwcagCatalog.Relation;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class KwcagReportTests {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final KwcagCatalog CATALOG = KwcagCatalog.load(JSON);

	/** 실제 LHR(Lighthouse 13.7.0)의 접근성 카테고리를 줄인 것. 상태마다 검사항목 하나씩 걸리게 골랐다 */
	private static final String LHR = """
			{
			  "lighthouseVersion": "13.7.0",
			  "categories": {
			    "accessibility": {
			      "id": "accessibility", "title": "접근성", "score": null,
			      "auditRefs": [
			        { "id": "image-alt", "weight": 10, "group": "a11y-names-labels" },
			        { "id": "image-redundant-alt", "weight": 0, "group": "a11y-names-labels" },
			        { "id": "button-name", "weight": 10, "group": "a11y-names-labels" },
			        { "id": "color-contrast", "weight": 7, "group": "a11y-color-contrast" },
			        { "id": "td-headers-attr", "weight": 0, "group": "a11y-tables-lists" },
			        { "id": "th-has-data-cells", "weight": 0, "group": "a11y-tables-lists" },
			        { "id": "tabindex", "weight": 0, "group": "a11y-navigation" },
			        { "id": "logical-tab-order", "weight": 0 },
			        { "id": "visual-order-follows-dom", "weight": 0 },
			        { "id": "html-has-lang", "weight": 7, "group": "a11y-language" },
			        { "id": "html-lang-valid", "weight": 0, "group": "a11y-language" },
			        { "id": "label-content-name-mismatch", "weight": 0, "group": "hidden" },
			        { "id": "meta-viewport", "weight": 10, "group": "a11y-best-practices" },
			        { "id": "future-audit", "weight": 3, "group": "a11y-best-practices" },
			        { "id": "not-in-audits", "weight": 0 }
			      ]
			    },
			    "performance": { "id": "performance", "score": 1, "auditRefs": [] }
			  },
			  "audits": {
			    "image-alt": { "id": "image-alt", "title": "alt 없음", "score": 0, "scoreDisplayMode": "binary",
			      "details": { "type": "table", "headings": [{ "key": "node", "valueType": "node" }],
			        "items": [{ "node": { "type": "node", "selector": "img.a" } },
			                  { "node": { "type": "node", "selector": "img.b" } }] } },
			    "image-redundant-alt": { "id": "image-redundant-alt", "title": "중복 alt", "score": 0,
			      "scoreDisplayMode": "binary",
			      "details": { "type": "table", "headings": [{ "key": "node", "valueType": "node" }],
			        "items": [{ "node": { "type": "node", "selector": "img.c" } }] } },
			    "button-name": { "id": "button-name", "title": "버튼 이름 있음", "score": 1, "scoreDisplayMode": "binary",
			      "details": { "type": "table", "headings": [], "items": [] } },
			    "color-contrast": { "id": "color-contrast", "title": "대비 충분", "score": 1, "scoreDisplayMode": "binary" },
			    "td-headers-attr": { "id": "td-headers-attr", "score": null, "scoreDisplayMode": "notApplicable" },
			    "th-has-data-cells": { "id": "th-has-data-cells", "score": null, "scoreDisplayMode": "notApplicable" },
			    "tabindex": { "id": "tabindex", "title": "tabindex > 0", "score": 0, "scoreDisplayMode": "binary",
			      "details": { "type": "table", "headings": [{ "key": "node", "valueType": "node" }],
			        "items": [{ "node": { "type": "node", "selector": "a" } }] } },
			    "logical-tab-order": { "id": "logical-tab-order", "score": null, "scoreDisplayMode": "manual" },
			    "visual-order-follows-dom": { "id": "visual-order-follows-dom", "score": null, "scoreDisplayMode": "manual" },
			    "html-has-lang": { "id": "html-has-lang", "title": "lang", "score": null, "scoreDisplayMode": "error",
			      "errorMessage": "axe 실행 실패" },
			    "html-lang-valid": { "id": "html-lang-valid", "score": null, "scoreDisplayMode": "notApplicable" },
			    "label-content-name-mismatch": { "id": "label-content-name-mismatch", "title": "레이블 불일치", "score": 0,
			      "scoreDisplayMode": "binary" },
			    "meta-viewport": { "id": "meta-viewport", "title": "확대 막음", "score": 0, "scoreDisplayMode": "binary",
			      "details": { "type": "table", "headings": [], "items": [] } },
			    "future-audit": { "id": "future-audit", "title": "새 audit", "score": 0, "scoreDisplayMode": "binary" }
			  }
			}
			""";

	private static KwcagResult report(String lhrJson) {
		JsonNode lhr = JSON.readTree(lhrJson);
		CategoryReport accessibility = LhrReport.categories(lhr, CATALOG)
			.stream()
			.filter(c -> c.id().equals("accessibility"))
			.findFirst()
			.orElse(null);
		return KwcagReport.of(lhr, CATALOG, accessibility);
	}

	private static List<Item> items(KwcagResult result) {
		return result.principles()
			.stream()
			.flatMap(p -> p.guidelines().stream())
			.flatMap(g -> g.items().stream())
			.toList();
	}

	private static Item item(KwcagResult result, String id) {
		return items(result).stream().filter(i -> i.id().equals(id)).findFirst().orElseThrow();
	}

	@Test
	void listsEveryItemOfTheStandardInSourceOrder() {
		KwcagResult result = report(LHR);

		assertThat(result.standard().id()).isEqualTo("KS X OT0003:2022");
		assertThat(result.mapping().revision()).isEqualTo(CATALOG.mapping().revision());
		assertThat(result.lighthouseMajorMatches()).isTrue();
		assertThat(result.principles()).extracting(KwcagResult.Principle::id).containsExactly("5", "6", "7", "8");
		assertThat(items(result)).hasSize(33);
		assertThat(items(result).getFirst().id()).isEqualTo("5.1.1");
		assertThat(item(result, "5.1.1").requirement()).isNotBlank();
		assertThat(item(result, "5.1.1").automatedScope()).isNotBlank();
		assertThat(item(result, "7.2.1").automatedScope()).isNull();
	}

	@Test
	void itemStatusFollowsLinkedAudits() {
		KwcagResult result = report(LHR);

		// image-alt(위반 관계)가 실패
		assertThat(item(result, "5.1.1").status()).isEqualTo(ItemStatus.VIOLATION);
		// 이은 audit이 오류(html-has-lang)라 판정할 수 없다
		assertThat(item(result, "7.1.1").status()).isEqualTo(ItemStatus.ERROR);
		// 참고 관계(tabindex)만 실패. manual(logical-tab-order)은 상태에 영향이 없다
		assertThat(item(result, "6.1.2").status()).isEqualTo(ItemStatus.REVIEW);
		// color-contrast 통과
		assertThat(item(result, "5.4.3").status()).isEqualTo(ItemStatus.NO_ISSUE_FOUND);
		// button-name 통과, 8.2.1의 다른 audit은 이 측정에 없다
		assertThat(item(result, "8.2.1").status()).isEqualTo(ItemStatus.NO_ISSUE_FOUND);
		// 표가 없는 페이지
		assertThat(item(result, "5.3.1").status()).isEqualTo(ItemStatus.NOT_APPLICABLE);
		// manual audit만 이어져 있다
		assertThat(item(result, "5.3.2").status()).isEqualTo(ItemStatus.NOT_CHECKED);
		assertThat(item(result, "5.3.2").audits()).extracting(LinkedAudit::id, LinkedAudit::outcome)
			.containsExactly(tuple("visual-order-follows-dom", AuditOutcome.MANUAL));
		// 이은 audit이 없다
		assertThat(item(result, "7.2.1").status()).isEqualTo(ItemStatus.NOT_CHECKED);
		assertThat(item(result, "7.2.1").audits()).isEmpty();
	}

	@Test
	void linkedAuditsCarryOwnTitleOutcomeNodesAndDeduction() {
		KwcagResult result = report(LHR);

		// 위반 관계 먼저, 그 안에서 실패 → 통과 순
		assertThat(item(result, "5.1.1").audits())
			.extracting(LinkedAudit::id, LinkedAudit::relation, LinkedAudit::outcome)
			.containsExactly(tuple("image-alt", Relation.VIOLATION, AuditOutcome.FAILED),
					tuple("button-name", Relation.VIOLATION, AuditOutcome.PASSED),
					tuple("image-redundant-alt", Relation.RELATED, AuditOutcome.FAILED));
		LinkedAudit imageAlt = item(result, "5.1.1").audits().getFirst();
		assertThat(imageAlt.title()).isEqualTo("이미지의 대체 텍스트(`alt`) 제공");
		assertThat(imageAlt.basis()).isNotBlank();
		assertThat(imageAlt.score()).isEqualTo(0.0);
		assertThat(imageAlt.nodeCount()).isEqualTo(2);

		// 감점은 감점 장부와 같은 값이다
		JsonNode lhr = JSON.readTree(LHR);
		Double ledgerDeduction = LhrReport.categories(lhr, CATALOG)
			.getFirst()
			.deductions()
			.stream()
			.filter(d -> d.id().equals("image-alt"))
			.map(Deduction::deduction)
			.findFirst()
			.orElseThrow();
		assertThat(imageAlt.deduction()).isEqualTo(ledgerDeduction);
		// 가중치가 0이면 감점이 없다
		assertThat(item(result, "5.1.1").audits().get(2).deduction()).isNull();
		// 통과한 audit은 감점이 없고 위반 요소 0개
		assertThat(item(result, "5.1.1").audits().get(1).deduction()).isNull();
		assertThat(item(result, "5.1.1").audits().get(1).nodeCount()).isZero();
	}

	@Test
	void auditWithoutStoredDetailsHasUnknownNodeCount() {
		// hidden 그룹은 worker가 details를 버린다 (4.7)
		LinkedAudit mismatch = item(report(LHR), "6.5.3").audits().getFirst();

		assertThat(item(report(LHR), "6.5.3").status()).isEqualTo(ItemStatus.VIOLATION);
		assertThat(mismatch.outcome()).isEqualTo(AuditOutcome.FAILED);
		assertThat(mismatch.nodeCount()).isNull();
	}

	@Test
	void unmappedAuditsAreSeparatedByReason() {
		List<UnmappedAudit> unmapped = report(LHR).unmappedAudits();

		assertThat(unmapped).extracting(UnmappedAudit::id, UnmappedAudit::reason)
			.containsExactly(tuple("meta-viewport", UnmappedReason.NO_KWCAG_ITEM),
					tuple("future-audit", UnmappedReason.NOT_IN_MAPPING));
		UnmappedAudit viewport = unmapped.getFirst();
		assertThat(viewport.title()).isEqualTo("화면 확대 막지 않기");
		assertThat(viewport.note()).contains("1.4.4");
		assertThat(viewport.outcome()).isEqualTo(AuditOutcome.FAILED);
		assertThat(viewport.deduction()).isPositive();
		// 매핑에 없으면 Lighthouse 제목을 쓰고 이유가 없다
		UnmappedAudit future = unmapped.get(1);
		assertThat(future.title()).isEqualTo("새 audit");
		assertThat(future.note()).isNull();
		assertThat(future.nodeCount()).isNull();
	}

	@Test
	void flagsMeasurementFromOtherLighthouseMajor() {
		assertThat(report(LHR.replace("\"13.7.0\"", "\"12.8.2\"")).lighthouseMajorMatches()).isFalse();
	}

	@Test
	void measurementWithoutAccessibilityHasNoResult() {
		assertThat(report("""
				{ "lighthouseVersion": "13.7.0",
				  "categories": { "performance": { "id": "performance", "score": 1, "auditRefs": [] } },
				  "audits": {} }
				""")).isNull();
	}

	@Test
	void statusPrecedenceIsViolationErrorReviewPassedNotApplicable() {
		LinkedAudit violationFailed = linked(Relation.VIOLATION, AuditOutcome.FAILED);
		LinkedAudit relatedFailed = linked(Relation.RELATED, AuditOutcome.FAILED);
		LinkedAudit error = linked(Relation.VIOLATION, AuditOutcome.ERROR);
		LinkedAudit passed = linked(Relation.VIOLATION, AuditOutcome.PASSED);
		LinkedAudit notApplicable = linked(Relation.VIOLATION, AuditOutcome.NOT_APPLICABLE);
		LinkedAudit manual = linked(Relation.RELATED, AuditOutcome.MANUAL);

		assertThat(KwcagReport.status(List.of(error, relatedFailed, violationFailed))).isEqualTo(ItemStatus.VIOLATION);
		assertThat(KwcagReport.status(List.of(relatedFailed, error, passed))).isEqualTo(ItemStatus.ERROR);
		// 참고 관계 audit의 오류는 상태를 정하지 않는다 (실패해도 위반이 아니므로)
		LinkedAudit relatedError = linked(Relation.RELATED, AuditOutcome.ERROR);
		assertThat(KwcagReport.status(List.of(relatedError, relatedFailed, passed))).isEqualTo(ItemStatus.REVIEW);
		assertThat(KwcagReport.status(List.of(relatedError, passed))).isEqualTo(ItemStatus.NO_ISSUE_FOUND);
		assertThat(KwcagReport.status(List.of(relatedError))).isEqualTo(ItemStatus.NOT_CHECKED);
		assertThat(KwcagReport.status(List.of(passed, relatedFailed))).isEqualTo(ItemStatus.REVIEW);
		assertThat(KwcagReport.status(List.of(notApplicable, passed, manual))).isEqualTo(ItemStatus.NO_ISSUE_FOUND);
		assertThat(KwcagReport.status(List.of(notApplicable, manual))).isEqualTo(ItemStatus.NOT_APPLICABLE);
		assertThat(KwcagReport.status(List.of(manual))).isEqualTo(ItemStatus.NOT_CHECKED);
		assertThat(KwcagReport.status(List.of())).isEqualTo(ItemStatus.NOT_CHECKED);
	}

	@Test
	void outcomeComesFromDisplayModeAndScore() {
		assertThat(KwcagReport.outcome(JSON.readTree("{\"scoreDisplayMode\": \"binary\", \"score\": 1}")))
			.isEqualTo(AuditOutcome.PASSED);
		assertThat(KwcagReport.outcome(JSON.readTree("{\"scoreDisplayMode\": \"numeric\", \"score\": 0.5}")))
			.isEqualTo(AuditOutcome.FAILED);
		assertThat(KwcagReport.outcome(JSON.readTree("{\"scoreDisplayMode\": \"binary\", \"score\": null}")))
			.isEqualTo(AuditOutcome.ERROR);
		assertThat(KwcagReport.outcome(JSON.readTree("{\"scoreDisplayMode\": \"informative\", \"score\": null}")))
			.isEqualTo(AuditOutcome.INFORMATIVE);
	}

	private static LinkedAudit linked(Relation relation, AuditOutcome outcome) {
		return new LinkedAudit("audit", "제목", relation, "근거", outcome, null, null, null);
	}

}
