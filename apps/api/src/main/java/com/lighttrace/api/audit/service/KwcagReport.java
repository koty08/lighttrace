package com.lighttrace.api.audit.service;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.service.AuditDetail.CategoryReport;
import com.lighttrace.api.audit.service.AuditDetail.Deduction;
import com.lighttrace.api.audit.service.KwcagResult.AuditOutcome;
import com.lighttrace.api.audit.service.KwcagResult.Guideline;
import com.lighttrace.api.audit.service.KwcagResult.Item;
import com.lighttrace.api.audit.service.KwcagResult.ItemRef;
import com.lighttrace.api.audit.service.KwcagResult.ItemStatus;
import com.lighttrace.api.audit.service.KwcagResult.Link;
import com.lighttrace.api.audit.service.KwcagResult.LinkedAudit;
import com.lighttrace.api.audit.service.KwcagResult.Principle;
import com.lighttrace.api.audit.service.KwcagResult.UnmappedAudit;
import com.lighttrace.api.audit.service.KwcagResult.UnmappedReason;
import com.lighttrace.api.kwcag.KwcagCatalog;
import com.lighttrace.api.kwcag.KwcagCatalog.ItemLink;
import com.lighttrace.api.kwcag.KwcagCatalog.MappedAudit;
import com.lighttrace.api.kwcag.KwcagCatalog.Relation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * 저장된 LHR의 접근성 결과에 KWCAG 매핑을 적용한다 (docs/architecture.md 4.12). 감점은 {@link LhrReport}가 계산한 값을 그대로 쓴다.
 */
final class KwcagReport {

	private static final Set<String> SCORED_DISPLAY_MODES = Set.of("binary", "numeric", "metricSavings");

	private KwcagReport() {
	}

	/**
	 * @param accessibility {@link LhrReport#categories}가 계산한 접근성 카테고리 (감점을 가져온다)
	 * @return 측정에 접근성 카테고리가 없으면 null
	 */
	static @Nullable KwcagResult of(JsonNode lhr, KwcagCatalog catalog, @Nullable CategoryReport accessibility) {
		JsonNode category = lhr.path("categories").path(Audit.ACCESSIBILITY);
		if (!category.isObject() || accessibility == null) {
			return null;
		}
		JsonNode audits = lhr.path("audits");
		Map<String, Double> deductions = new HashMap<>();
		for (Deduction d : accessibility.deductions()) {
			deductions.put(d.id(), d.deduction());
		}

		// 검사항목 ID → 이 측정에 있는 이은 audit
		Map<String, List<LinkedAudit>> linked = new LinkedHashMap<>();
		List<UnmappedAudit> unmapped = new ArrayList<>();
		for (JsonNode ref : category.path("auditRefs")) {
			String id = ref.path("id").asString("");
			JsonNode audit = audits.path(id);
			if (audit.isMissingNode()) {
				continue;
			}
			AuditOutcome outcome = outcome(audit);
			Double score = number(audit.path("score"));
			Integer nodeCount = nodeCount(audit);
			Double deduction = deductions.get(id);
			Optional<MappedAudit> mapped = catalog.audit(id);
			if (mapped.isEmpty() || mapped.get().items().isEmpty()) {
				unmapped.add(new UnmappedAudit(id, title(id, text(audit.path("title")), catalog),
						mapped.isEmpty() ? UnmappedReason.NOT_IN_MAPPING : UnmappedReason.NO_KWCAG_ITEM,
						mapped.map(MappedAudit::note).orElse(null), outcome, score, nodeCount, deduction));
				continue;
			}
			for (ItemLink link : mapped.get().items()) {
				linked.computeIfAbsent(link.itemId(), k -> new ArrayList<>())
					.add(new LinkedAudit(id, mapped.get().title(), link.relation(), link.basis(), outcome, score,
							nodeCount, deduction));
			}
		}

		List<Principle> principles = new ArrayList<>();
		for (KwcagCatalog.Principle p : catalog.principles()) {
			List<Guideline> guidelines = new ArrayList<>();
			for (KwcagCatalog.Guideline g : p.guidelines()) {
				List<Item> items = new ArrayList<>();
				for (KwcagCatalog.Item i : g.items()) {
					List<LinkedAudit> itemAudits = new ArrayList<>(linked.getOrDefault(i.id(), List.of()));
					itemAudits.sort(Comparator.comparing(LinkedAudit::relation)
						.thenComparing(LinkedAudit::outcome)
						.thenComparing(LinkedAudit::id));
					items.add(new Item(i.id(), i.name(), i.requirement(), i.automatedScope(), status(itemAudits),
							List.copyOf(itemAudits)));
				}
				guidelines.add(new Guideline(g.id(), g.name(), List.copyOf(items)));
			}
			principles.add(new Principle(p.id(), p.name(), List.copyOf(guidelines)));
		}

		String lighthouseVersion = text(lhr.path("lighthouseVersion"));
		return new KwcagResult(catalog.standard(), catalog.mapping(), catalog.matchesLighthouseMajor(lighthouseVersion),
				List.copyOf(principles), List.copyOf(unmapped));
	}

	/**
	 * {@link ItemStatus}의 순서대로 처음 맞는 상태. 오류는 위반 관계 audit만 센다: 참고 관계 audit은 실패해도 위반이 아니므로, 그
	 * audit을 판정하지 못했다고 검사항목 전체를 판정할 수 없게 되지는 않는다
	 */
	static ItemStatus status(List<LinkedAudit> audits) {
		boolean violation = false;
		boolean error = false;
		boolean review = false;
		boolean passed = false;
		boolean notApplicable = false;
		for (LinkedAudit a : audits) {
			switch (a.outcome()) {
				case FAILED -> {
					if (a.relation() == Relation.VIOLATION) {
						violation = true;
					}
					else {
						review = true;
					}
				}
				case ERROR -> {
					if (a.relation() == Relation.VIOLATION) {
						error = true;
					}
				}
				case PASSED -> passed = true;
				case NOT_APPLICABLE -> notApplicable = true;
				case MANUAL, INFORMATIVE -> {
				}
			}
		}
		if (violation) {
			return ItemStatus.VIOLATION;
		}
		if (error) {
			return ItemStatus.ERROR;
		}
		if (review) {
			return ItemStatus.REVIEW;
		}
		if (passed) {
			return ItemStatus.NO_ISSUE_FOUND;
		}
		return notApplicable ? ItemStatus.NOT_APPLICABLE : ItemStatus.NOT_CHECKED;
	}

	static AuditOutcome outcome(JsonNode audit) {
		String mode = audit.path("scoreDisplayMode").asString("");
		Double score = number(audit.path("score"));
		return switch (mode) {
			case "error" -> AuditOutcome.ERROR;
			case "notApplicable" -> AuditOutcome.NOT_APPLICABLE;
			case "manual" -> AuditOutcome.MANUAL;
			default -> {
				if (!SCORED_DISPLAY_MODES.contains(mode)) {
					yield AuditOutcome.INFORMATIVE;
				}
				// 점수를 내는 audit인데 점수가 없으면 판정하지 못한 것이다
				if (score == null) {
					yield AuditOutcome.ERROR;
				}
				yield score >= 1 ? AuditOutcome.PASSED : AuditOutcome.FAILED;
			}
		};
	}

	/** 접근성 audit의 화면 제목. 매핑에 있으면 직접 쓴 제목, 없으면 Lighthouse 제목 */
	static @Nullable String title(String auditId, @Nullable String lighthouseTitle, KwcagCatalog catalog) {
		return catalog.audit(auditId).map(MappedAudit::title).orElse(lighthouseTitle);
	}

	/** 접근성 audit 하나가 이어진 검사항목 */
	static Link link(String auditId, KwcagCatalog catalog) {
		return catalog.audit(auditId)
			.map(a -> new Link(a.items().stream().map(i -> new ItemRef(i.itemId(), i.relation())).toList(),
					a.items().isEmpty() ? UnmappedReason.NO_KWCAG_ITEM : null))
			.orElseGet(() -> new Link(List.of(), UnmappedReason.NOT_IN_MAPPING));
	}

	private static @Nullable Integer nodeCount(JsonNode audit) {
		JsonNode details = audit.path("details");
		return details.isObject() ? LhrReport.nodes(details).size() : null;
	}

	private static @Nullable String text(JsonNode node) {
		return node.isString() ? node.asString() : null;
	}

	private static @Nullable Double number(JsonNode node) {
		return node.isNumber() ? node.asDouble() : null;
	}

}
