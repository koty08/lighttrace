package com.lighttrace.api.audit.service;

import com.lighttrace.api.audit.service.AuditDetail.CategoryReport;
import com.lighttrace.api.audit.service.AuditDetail.Deduction;
import com.lighttrace.api.audit.service.AuditDetail.Metric;
import com.lighttrace.api.audit.service.AuditDetail.Suggestion;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Cell;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Contributor;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Heading;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.MetricContributors;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Node;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Table;
import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.kwcag.KwcagCatalog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.MissingNode;

/**
 * 저장된 LHR(worker가 잘라 보낸 것, docs/architecture.md 4.7)을 리포트 화면에 맞게 읽는다. 감점 계산은 4.10.
 */
final class LhrReport {

	/** 점수가 0~1로 나오는 audit. informative·manual·notApplicable은 통과/실패가 없다 */
	private static final Set<String> SCORED_DISPLAY_MODES = Set.of("binary", "numeric", "metricSavings");

	/** Lighthouse가 점수를 내지 못한 audit. 가중치가 있으면 카테고리 점수도 null이 된다 */
	private static final String ERROR_MODE = "error";

	/** 통과/실패 없이 정보만 주는 audit. 성능 진단(LCP 분석 등)은 Lighthouse 리포트에서 통과하지 않은 것으로 보여 준다 */
	private static final String INFORMATIVE_MODE = "informative";

	private static final String METRICS_GROUP = "metrics";

	/** Lighthouse 리포트도 보여 주지 않는 원자료 그룹 (worker가 details를 버린다) */
	private static final String HIDDEN_GROUP = "hidden";

	/** 리포트에 보여 줄 카테고리 순서 */
	private static final List<String> CATEGORY_ORDER = List.of(Audit.ACCESSIBILITY, Audit.PERFORMANCE);

	private static final Set<String> TABLE_TYPES = Set.of("table", "opportunity");

	private static final Set<String> NUMBER_TYPES = Set.of("numeric", "ms", "timespanMs", "bytes");

	private LhrReport() {
	}

	static String lighthouseVersion(JsonNode lhr) {
		return text(lhr.path("lighthouseVersion"));
	}

	/**
	 * 카테고리 리포트를 {@link #CATEGORY_ORDER} 순서로, 그 밖의 카테고리는 id 순으로 뒤에 둔다. jsonb는 객체 키를 길이순으로
	 * 다시 정렬해 저장하므로 LHR의 카테고리 순서를 그대로 쓸 수 없다.
	 * <p>
	 * 접근성 카테고리의 감점·개선 제안은 제목을 KWCAG 매핑에 직접 쓴 것으로 바꾸고 이어진 검사항목을 붙인다 (4.12).
	 */
	static List<CategoryReport> categories(JsonNode lhr, KwcagCatalog catalog) {
		List<CategoryReport> categories = new ArrayList<>();
		for (JsonNode category : lhr.path("categories")) {
			categories.add(category(category, lhr.path("audits"), catalog));
		}
		categories.sort(Comparator.comparingInt(LhrReport::categoryRank).thenComparing(CategoryReport::id));
		return categories;
	}

	private static int categoryRank(CategoryReport category) {
		int rank = CATEGORY_ORDER.indexOf(category.id());
		return rank < 0 ? CATEGORY_ORDER.size() : rank;
	}

	private static CategoryReport category(JsonNode category, JsonNode audits, KwcagCatalog catalog) {
		boolean accessibility = Audit.ACCESSIBILITY.equals(category.path("id").asString(""));
		double weightTotal = 0;
		for (JsonNode ref : category.path("auditRefs")) {
			weightTotal += ref.path("weight").asDouble(0);
		}

		int passed = 0;
		List<Deduction> deductions = new ArrayList<>();
		List<Suggestion> suggestions = new ArrayList<>();
		List<Metric> metrics = new ArrayList<>();
		for (JsonNode ref : category.path("auditRefs")) {
			String id = ref.path("id").asString("");
			String group = text(ref.path("group"));
			double weight = ref.path("weight").asDouble(0);
			JsonNode audit = audits.path(id);
			if (audit.isMissingNode()) {
				continue;
			}
			Double score = number(audit.path("score"));
			String mode = audit.path("scoreDisplayMode").asString("");

			if (METRICS_GROUP.equals(group)) {
				metrics.add(new Metric(id, text(audit.path("title")), number(audit.path("numericValue")),
						text(audit.path("numericUnit")), text(audit.path("displayValue")), score));
			}
			String title = accessibility ? KwcagReport.title(id, text(audit.path("title")), catalog)
					: text(audit.path("title"));
			KwcagResult.Link kwcag = accessibility ? KwcagReport.link(id, catalog) : null;
			if (weight > 0 && score == null && ERROR_MODE.equals(mode)) {
				deductions.add(deduction(id, title, audit, null, weight, null, kwcag));
			}
			else if (weight > 0 && score != null && SCORED_DISPLAY_MODES.contains(mode)) {
				if (score >= 1) {
					passed++;
				}
				else {
					deductions.add(deduction(id, title, audit, score, weight, 100 * weight * (1 - score) / weightTotal,
							kwcag));
				}
			}
			else if (weight == 0 && score != null && score < 1 && SCORED_DISPLAY_MODES.contains(mode)
					&& !HIDDEN_GROUP.equals(group)) {
				suggestions.add(new Suggestion(id, title, score, mode, nodes(audit.path("details")).size(),
						text(audit.path("displayValue")), kwcag));
			}
		}
		// 감점이 큰 순. 점수를 내지 못한 audit(감점 null)은 맨 뒤
		deductions.sort(Comparator.comparing(Deduction::deduction, Comparator.nullsLast(Comparator.reverseOrder()))
			.thenComparing(Deduction::id));

		return new CategoryReport(category.path("id").asString(""), text(category.path("title")),
				number(category.path("score")), passed, deductions, suggestions, metrics);
	}

	private static Deduction deduction(String id, String title, JsonNode audit, Double score, double weight,
			Double deduction, KwcagResult.Link kwcag) {
		return new Deduction(id, title, score, text(audit.path("scoreDisplayMode")), weight, deduction,
				nodes(audit.path("details")).size(), text(audit.path("displayValue")), kwcag);
	}

	/** 성능 등 접근성이 아닌 audit의 상세 */
	static LighthouseAuditDetail lighthouseAudit(JsonNode audit) {
		return lighthouseAudit(audit, MissingNode.getInstance(), null);
	}

	/**
	 * @param metricContext 그 audit이 성능 지표일 때 저장소가 함께 꺼낸 성능 auditRefs와 audit 요약
	 * ({@code AuditLhrRepository.findLighthouseAudit}). 지표가 아니면 없다
	 * @param catalog 접근성 카테고리의 audit이면 KWCAG 매핑(제목을 바꾸고 이어진 검사항목을 붙인다), 아니면 null
	 */
	static LighthouseAuditDetail lighthouseAudit(JsonNode audit, JsonNode metricContext,
			@Nullable KwcagCatalog catalog) {
		String id = audit.path("id").asString("");
		JsonNode details = audit.path("details");
		List<Table> tables = new ArrayList<>();
		for (JsonNode table : detailTables(details)) {
			List<Heading> headings = headings(table);
			// 위반 요소 열뿐인 표(접근성 audit)는 nodes에 모두 담기므로 따로 내보내지 않는다
			if (headings.isEmpty() || headings.stream().allMatch(h -> "node".equals(h.valueType()))) {
				continue;
			}
			List<List<Cell>> rows = new ArrayList<>();
			for (JsonNode item : table.path("items")) {
				List<Cell> row = new ArrayList<>(headings.size());
				for (Heading heading : headings) {
					row.add(heading.key() == null ? Cell.EMPTY : cell(item.path(heading.key()), heading.valueType()));
				}
				rows.add(row);
			}
			tables.add(new Table(headings, rows));
		}
		String title = catalog == null ? text(audit.path("title"))
				: KwcagReport.title(id, text(audit.path("title")), catalog);
		return new LighthouseAuditDetail(id, title, text(audit.path("description")), number(audit.path("score")),
				text(audit.path("scoreDisplayMode")), text(audit.path("displayValue")), nodes(details), tables,
				contributors(id, metricContext), catalog == null ? null : KwcagReport.link(id, catalog));
	}

	/**
	 * 성능 지표에 영향을 준 audit을 Lighthouse 리포트의 지표 필터와 같은 기준으로 고른다: metricSavings에 그 지표 키가 있고(값이 0이어도),
	 * 통과하지 않았으며(informative 포함), 지표·hidden 그룹이 아닌 audit. 정렬은 이 화면이 "무엇이 이 지표를 늦췄나"를 보여 주므로
	 * 리포트와 달리 줄일 수 있는 양을 먼저 본다.
	 */
	static MetricContributors contributors(String metricId, JsonNode metricContext) {
		if (!metricContext.isObject()) {
			return null;
		}
		String acronym = null;
		for (JsonNode ref : metricContext.path("auditRefs")) {
			if (metricId.equals(ref.path("id").asString("")) && METRICS_GROUP.equals(text(ref.path("group")))) {
				acronym = text(ref.path("acronym"));
			}
		}
		if (acronym == null) {
			return null;
		}
		JsonNode audits = metricContext.path("audits");
		boolean recorded = false;
		for (JsonNode audit : audits) {
			recorded |= audit.path("metricSavings").isObject();
		}

		List<Contributor> contributors = new ArrayList<>();
		for (JsonNode ref : metricContext.path("auditRefs")) {
			String group = text(ref.path("group"));
			if (METRICS_GROUP.equals(group) || HIDDEN_GROUP.equals(group)) {
				continue;
			}
			String id = ref.path("id").asString("");
			JsonNode audit = audits.path(id);
			JsonNode savings = audit.path("metricSavings").path(acronym);
			Double score = number(audit.path("score"));
			String mode = audit.path("scoreDisplayMode").asString("");
			boolean notPassed = INFORMATIVE_MODE.equals(mode)
					|| (score != null && score < 1 && SCORED_DISPLAY_MODES.contains(mode));
			if (savings.isNumber() && notPassed) {
				contributors.add(new Contributor(id, text(audit.path("title")), score, mode, savings.asDouble(),
						text(audit.path("displayValue"))));
			}
		}
		contributors.sort(Comparator.comparingDouble(Contributor::savings)
			.reversed()
			.thenComparingDouble(c -> c.score() == null ? 1 : c.score()) // 점수를 내지 못한 audit은 뒤로
			.thenComparing(Contributor::id));
		return new MetricContributors(acronym, recorded, contributors);
	}

	/**
	 * details의 요소 값(type: node)을 순서대로 모은다.
	 * <ul>
	 * <li>표: 한 행에서 처음 나오는 요소 하나씩. "처음"은 headings(배열) 열 순서다. jsonb는 행 객체의 키 순서를 지키지 않으므로, 열
	 * 순서로 찾지 못했을 때만 행의 값을 훑는다</li>
	 * <li>list 안에 표와 나란히 놓인 요소: lcp-breakdown-insight의 LCP 요소처럼 표 밖에 있는 것</li>
	 * </ul>
	 */
	static List<Node> nodes(JsonNode details) {
		List<Node> nodes = new ArrayList<>();
		collectNodes(details, nodes);
		return nodes;
	}

	private static void collectNodes(JsonNode details, List<Node> nodes) {
		String type = details.path("type").asString("");
		if (TABLE_TYPES.contains(type)) {
			List<String> keys = new ArrayList<>();
			for (JsonNode heading : details.path("headings")) {
				String key = text(heading.path("key"));
				if (key != null) {
					keys.add(key);
				}
			}
			for (JsonNode item : details.path("items")) {
				JsonNode node = firstNode(item, keys);
				if (node != null) {
					nodes.add(node(node));
				}
			}
		}
		else if ("list".equals(type)) {
			for (JsonNode item : details.path("items")) {
				collectNodes(item, nodes);
			}
		}
		else if ("list-section".equals(type)) {
			collectNodes(details.path("value"), nodes);
		}
		else if (isNode(details)) {
			nodes.add(node(details));
		}
	}

	private static Node node(JsonNode node) {
		return new Node(text(node.path("selector")), text(node.path("snippet")), text(node.path("explanation")),
				text(node.path("nodeLabel")));
	}

	private static JsonNode firstNode(JsonNode item, List<String> keys) {
		for (String key : keys) {
			if (isNode(item.path(key))) {
				return item.path(key);
			}
		}
		for (JsonNode value : item) {
			if (isNode(value)) {
				return value;
			}
		}
		return null;
	}

	/** details 안의 표. list 형식(insight 등)이면 그 안의 표를 모두 꺼낸다 */
	private static List<JsonNode> detailTables(JsonNode details) {
		List<JsonNode> tables = new ArrayList<>();
		collectTables(details, tables);
		return tables;
	}

	private static void collectTables(JsonNode details, List<JsonNode> tables) {
		String type = details.path("type").asString("");
		if (TABLE_TYPES.contains(type)) {
			tables.add(details);
		}
		else if ("list".equals(type)) {
			for (JsonNode item : details.path("items")) {
				collectTables(item, tables);
			}
		}
		else if ("list-section".equals(type)) {
			collectTables(details.path("value"), tables);
		}
	}

	private static List<Heading> headings(JsonNode table) {
		List<Heading> headings = new ArrayList<>();
		for (JsonNode heading : table.path("headings")) {
			headings.add(new Heading(text(heading.path("key")), text(heading.path("label")),
					text(heading.path("valueType"))));
		}
		return headings;
	}

	private static Cell cell(JsonNode value, String headingType) {
		if (value.isMissingNode() || value.isNull()) {
			return Cell.EMPTY;
		}
		if (value.isNumber()) {
			return new Cell(headingType, null, value.asDouble());
		}
		if (value.isString()) {
			return new Cell(headingType, value.asString(), null);
		}
		if (value.isBoolean()) {
			return new Cell(headingType, String.valueOf(value.asBoolean()), null);
		}
		if (!value.isObject()) {
			return Cell.EMPTY;
		}
		String type = value.path("type").asString(headingType);
		return switch (type) {
			case "node" -> new Cell(type, firstText(value.path("nodeLabel"), value.path("selector")), null);
			case "url", "code", "text" -> new Cell(type, text(value.path("value")), null);
			case "link" -> new Cell(type, firstText(value.path("text"), value.path("url")), null);
			case "source-location" -> new Cell(type, text(value.path("url")), null);
			default -> NUMBER_TYPES.contains(type) ? new Cell(type, null, number(value.path("value")))
					: new Cell(type, null, null);
		};
	}

	private static boolean isNode(JsonNode value) {
		return value.isObject() && "node".equals(value.path("type").asString(""));
	}

	/** 첫 값이 없거나 비어 있으면 둘째 값 */
	private static String firstText(JsonNode first, JsonNode second) {
		String text = text(first);
		return text != null && !text.isBlank() ? text : text(second);
	}

	private static String text(JsonNode node) {
		return node.isString() ? node.asString() : null;
	}

	private static Double number(JsonNode node) {
		return node.isNumber() ? node.asDouble() : null;
	}

}
