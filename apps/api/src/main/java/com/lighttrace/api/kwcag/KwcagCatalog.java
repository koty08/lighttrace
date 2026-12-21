package com.lighttrace.api.kwcag;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * KWCAG 검사항목 목록과 Lighthouse 접근성 audit 매핑 (packages/kwcag, docs/architecture.md 4.12).
 * <p>
 * 빌드가 packages/kwcag/data의 JSON을 리소스 {@code kwcag/}로 복사한다. 두 파일이 서로 맞지 않으면(없는 검사항목을 가리키는
 * 매핑 등) 읽을 때 실패해 api가 뜨지 않는다. 스키마 검사는 packages/kwcag의 테스트가 맡고, 여기서는 api가 기대는 것만 확인한다.
 */
public final class KwcagCatalog {

	static final String STANDARD_RESOURCE = "kwcag/kwcag-2.2.json";

	/** Lighthouse 메이저를 올리면 새 매핑 파일로 바꾼다 (packages/kwcag/README.md) */
	static final String MAPPING_RESOURCE = "kwcag/lighthouse-13.json";

	private final Standard standard;

	private final Mapping mapping;

	private final List<Principle> principles;

	private final Map<String, MappedAudit> audits;

	private KwcagCatalog(Standard standard, Mapping mapping, List<Principle> principles,
			Map<String, MappedAudit> audits) {
		this.standard = standard;
		this.mapping = mapping;
		this.principles = principles;
		this.audits = audits;
	}

	/** 클래스패스의 {@code kwcag/}에서 읽는다 */
	public static KwcagCatalog load(JsonMapper jsonMapper) {
		return of(readResource(jsonMapper, STANDARD_RESOURCE), readResource(jsonMapper, MAPPING_RESOURCE));
	}

	private static JsonNode readResource(JsonMapper jsonMapper, String name) {
		try (InputStream in = KwcagCatalog.class.getClassLoader().getResourceAsStream(name)) {
			if (in == null) {
				throw new IllegalStateException(
						"KWCAG 데이터 " + name + "가 클래스패스에 없습니다. Gradle processResources가 packages/kwcag/data를 복사합니다");
			}
			return jsonMapper.readTree(in);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	/**
	 * @param standardJson kwcag-2.2.json
	 * @param mappingJson lighthouse-13.json
	 * @throws IllegalStateException 두 파일이 서로 맞지 않거나 api가 기대는 값이 비어 있을 때. 문제를 모두 모아 알린다
	 */
	public static KwcagCatalog of(JsonNode standardJson, JsonNode mappingJson) {
		List<String> problems = new ArrayList<>();

		JsonNode s = standardJson.path("standard");
		Standard standard = new Standard(required(s, "id", "standard", problems),
				required(s, "name", "standard", problems), required(s, "version", "standard", problems),
				required(s, "revisedAt", "standard", problems));

		List<Principle> principles = new ArrayList<>();
		Set<String> itemIds = new LinkedHashSet<>();
		for (JsonNode p : standardJson.path("principles")) {
			List<Guideline> guidelines = new ArrayList<>();
			for (JsonNode g : p.path("guidelines")) {
				List<Item> items = new ArrayList<>();
				for (JsonNode i : g.path("items")) {
					String id = required(i, "id", "검사항목", problems);
					if (id != null && !itemIds.add(id)) {
						problems.add("검사항목 " + id + "가 두 번 나옵니다");
					}
					items.add(new Item(id, required(i, "name", "검사항목 " + id, problems),
							required(i, "requirement", "검사항목 " + id, problems), text(i.path("automatedScope"))));
				}
				guidelines.add(new Guideline(required(g, "id", "지침", problems), required(g, "name", "지침", problems),
						List.copyOf(items)));
			}
			principles.add(new Principle(required(p, "id", "원칙", problems), required(p, "name", "원칙", problems),
					List.copyOf(guidelines)));
		}
		if (itemIds.isEmpty()) {
			problems.add("검사항목이 없습니다");
		}

		Mapping mapping = new Mapping(required(mappingJson, "revision", "매핑", problems),
				required(mappingJson, "kwcag", "매핑", problems), required(mappingJson, "lighthouse", "매핑", problems),
				required(mappingJson, "axeCore", "매핑", problems));
		if (mapping.kwcag() != null && !mapping.kwcag().equals(standard.version())) {
			problems.add("매핑은 KWCAG " + mapping.kwcag() + "에 이었는데 검사항목 목록은 " + standard.version() + "입니다");
		}

		Map<String, MappedAudit> audits = new LinkedHashMap<>();
		for (Map.Entry<String, JsonNode> entry : mappingJson.path("audits").properties()) {
			String auditId = entry.getKey();
			JsonNode a = entry.getValue();
			List<ItemLink> links = new ArrayList<>();
			for (JsonNode link : a.path("items")) {
				String itemId = required(link, "id", "audit " + auditId + "의 검사항목", problems);
				if (itemId != null && !itemIds.contains(itemId)) {
					problems.add("audit " + auditId + "가 없는 검사항목 " + itemId + "를 가리킵니다");
				}
				links.add(new ItemLink(itemId, relation(auditId, link.path("relation"), problems),
						required(link, "basis", "audit " + auditId + "의 검사항목 " + itemId, problems)));
			}
			String note = text(a.path("note"));
			if (links.isEmpty() && note == null) {
				problems.add("audit " + auditId + "는 이은 검사항목이 없는데 이유(note)가 없습니다");
			}
			audits.put(auditId,
					new MappedAudit(auditId, required(a, "title", "audit " + auditId, problems), List.copyOf(links),
							note));
		}
		if (audits.isEmpty()) {
			problems.add("매핑한 audit이 없습니다");
		}

		if (!problems.isEmpty()) {
			throw new IllegalStateException("KWCAG 데이터가 올바르지 않습니다: " + String.join("; ", problems));
		}
		return new KwcagCatalog(standard, mapping, List.copyOf(principles), Collections.unmodifiableMap(audits));
	}

	private static Relation relation(String auditId, JsonNode value, List<String> problems) {
		String text = text(value);
		if ("violation".equals(text)) {
			return Relation.VIOLATION;
		}
		if ("related".equals(text)) {
			return Relation.RELATED;
		}
		problems.add("audit " + auditId + "의 relation이 violation·related가 아닙니다: " + text);
		return Relation.RELATED;
	}

	private static String required(JsonNode node, String field, String where, List<String> problems) {
		String value = text(node.path(field));
		if (value == null || value.isBlank()) {
			problems.add(where + "에 " + field + "가 없습니다");
		}
		return value;
	}

	private static @Nullable String text(JsonNode node) {
		return node.isString() ? node.asString() : null;
	}

	public Standard standard() {
		return standard;
	}

	public Mapping mapping() {
		return mapping;
	}

	/** 원칙·지침·검사항목. 원문 순서 */
	public List<Principle> principles() {
		return principles;
	}

	/** 매핑에 적힌 audit. Lighthouse가 바뀌어 매핑에 없는 audit이면 비어 있다 */
	public Optional<MappedAudit> audit(String lighthouseAuditId) {
		return Optional.ofNullable(audits.get(lighthouseAuditId));
	}

	/** 매핑에 적힌 audit 전부. 매핑 파일의 순서(audit ID 순) */
	public List<MappedAudit> audits() {
		return List.copyOf(audits.values());
	}

	/**
	 * 측정에 쓴 Lighthouse가 매핑을 확인한 Lighthouse와 메이저 버전이 같은지. 버전을 알 수 없으면 false
	 */
	public boolean matchesLighthouseMajor(@Nullable String lighthouseVersion) {
		return lighthouseVersion != null && major(lighthouseVersion).equals(major(mapping.lighthouse()));
	}

	private static String major(String version) {
		int dot = version.indexOf('.');
		return dot < 0 ? version : version.substring(0, dot);
	}

	/**
	 * @param id 표준 번호 (KS X OT0003:2022)
	 * @param version KWCAG 판 (2.2)
	 * @param revisedAt 개정일 (2022-12-28)
	 */
	public record Standard(String id, String name, String version, String revisedAt) {
	}

	/**
	 * @param revision 매핑 판 (고친 날짜)
	 * @param kwcag 이은 KWCAG 판
	 * @param lighthouse 매핑을 만들 때 확인한 Lighthouse 버전
	 * @param axeCore 그 Lighthouse가 쓰는 axe-core 버전
	 */
	public record Mapping(String revision, String kwcag, String lighthouse, String axeCore) {
	}

	public record Principle(String id, String name, List<Guideline> guidelines) {
	}

	public record Guideline(String id, String name, List<Item> items) {
	}

	/**
	 * @param requirement 원문의 요구 문장
	 * @param automatedScope 자동 검사가 확인하는 범위. 자동 검사가 닿지 않으면 null
	 */
	public record Item(String id, String name, String requirement, @Nullable String automatedScope) {
	}

	/**
	 * @param title 직접 쓴 제목. Lighthouse 한국어 제목 대신 쓴다
	 * @param items 이은 검사항목. 비어 있으면 대응 검사항목이 없다고 판단한 것이다
	 * @param note 잇지 않은 이유 등
	 */
	public record MappedAudit(String id, String title, List<ItemLink> items, @Nullable String note) {
	}

	/**
	 * @param basis 판단 근거 (axe 태그 또는 KWCAG 해설)
	 */
	public record ItemLink(String itemId, Relation relation, String basis) {
	}

	/** audit과 검사항목의 관계 */
	public enum Relation {

		/** audit이 실패하면 검사항목 위반으로 센다 */
		VIOLATION,

		/** 실패하면 확인을 권한다. 위반으로 세지 않는다 (best-practice·experimental·AAA 규칙, manual audit) */
		RELATED

	}

}
