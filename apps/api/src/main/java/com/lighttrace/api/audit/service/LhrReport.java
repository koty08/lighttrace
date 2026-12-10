package com.lighttrace.api.audit.service;

import com.lighttrace.api.audit.service.AuditDetail.CategoryReport;
import com.lighttrace.api.audit.service.AuditDetail.Deduction;
import com.lighttrace.api.audit.service.AuditDetail.Metric;
import com.lighttrace.api.audit.service.AuditDetail.Suggestion;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Cell;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Heading;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Node;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Table;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * 저장된 LHR(worker가 잘라 보낸 것, docs/architecture.md 4.7)을 리포트 화면에 맞게 읽는다. 감점 계산은 4.10.
 */
final class LhrReport {

	/** 점수가 0~1로 나오는 audit. informative·manual·notApplicable은 통과/실패가 없다 */
	private static final Set<String> SCORED_DISPLAY_MODES = Set.of("binary", "numeric", "metricSavings");

	/** Lighthouse가 점수를 내지 못한 audit. 가중치가 있으면 카테고리 점수도 null이 된다 */
	private static final String ERROR_MODE = "error";

	private static final String METRICS_GROUP = "metrics";

	/** Lighthouse 리포트도 보여 주지 않는 원자료 그룹 (worker가 details를 버린다) */
	private static final String HIDDEN_GROUP = "hidden";

	/** 리포트에 보여 줄 카테고리 순서 */
	private static final List<String> CATEGORY_ORDER = List.of("accessibility", "performance");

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
	 */
	static List<CategoryReport> categories(JsonNode lhr) {
		List<CategoryReport> categories = new ArrayList<>();
		for (JsonNode category : lhr.path("categories")) {
			categories.add(category(category, lhr.path("audits")));
		}
		categories.sort(Comparator.comparingInt(LhrReport::categoryRank).thenComparing(CategoryReport::id));
		return categories;
	}

	private static int categoryRank(CategoryReport category) {
		int rank = CATEGORY_ORDER.indexOf(category.id());
		return rank < 0 ? CATEGORY_ORDER.size() : rank;
	}

	private static CategoryReport category(JsonNode category, JsonNode audits) {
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
			if (weight > 0 && score == null && ERROR_MODE.equals(mode)) {
				deductions.add(deduction(id, audit, null, weight, null));
			}
			else if (weight > 0 && score != null && SCORED_DISPLAY_MODES.contains(mode)) {
				if (score >= 1) {
					passed++;
				}
				else {
					deductions.add(deduction(id, audit, score, weight, 100 * weight * (1 - score) / weightTotal));
				}
			}
			else if (weight == 0 && score != null && score < 1 && SCORED_DISPLAY_MODES.contains(mode)
					&& !HIDDEN_GROUP.equals(group)) {
				suggestions.add(new Suggestion(id, text(audit.path("title")), score, mode,
						nodes(audit.path("details")).size(), text(audit.path("displayValue"))));
			}
		}
		// 감점이 큰 순. 점수를 내지 못한 audit(감점 null)은 맨 뒤
		deductions.sort(Comparator.comparing(Deduction::deduction, Comparator.nullsLast(Comparator.reverseOrder()))
			.thenComparing(Deduction::id));

		return new CategoryReport(category.path("id").asString(""), text(category.path("title")),
				number(category.path("score")), passed, deductions, suggestions, metrics);
	}

	private static Deduction deduction(String id, JsonNode audit, Double score, double weight, Double deduction) {
		return new Deduction(id, text(audit.path("title")), score, text(audit.path("scoreDisplayMode")), weight,
				deduction, nodes(audit.path("details")).size(), text(audit.path("displayValue")));
	}

	static LighthouseAuditDetail lighthouseAudit(JsonNode audit) {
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
		return new LighthouseAuditDetail(audit.path("id").asString(""), text(audit.path("title")),
				text(audit.path("description")), number(audit.path("score")),
				text(audit.path("scoreDisplayMode")), text(audit.path("displayValue")), nodes(details), tables);
	}

	/**
	 * 표 한 행에서 처음 나오는 요소 값(type: node)을 하나씩 모은다. "처음"은 headings(배열) 열 순서다. jsonb는 행 객체의 키
	 * 순서를 지키지 않으므로, 열 순서로 찾지 못했을 때만 행의 값을 훑는다.
	 */
	static List<Node> nodes(JsonNode details) {
		List<Node> nodes = new ArrayList<>();
		for (JsonNode table : detailTables(details)) {
			List<String> keys = new ArrayList<>();
			for (JsonNode heading : table.path("headings")) {
				String key = text(heading.path("key"));
				if (key != null) {
					keys.add(key);
				}
			}
			for (JsonNode item : table.path("items")) {
				JsonNode node = firstNode(item, keys);
				if (node != null) {
					nodes.add(new Node(text(node.path("selector")), text(node.path("snippet")),
							text(node.path("explanation")), text(node.path("nodeLabel"))));
				}
			}
		}
		return nodes;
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
