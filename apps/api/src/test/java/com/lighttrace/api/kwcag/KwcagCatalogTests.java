package com.lighttrace.api.kwcag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.assertj.core.groups.Tuple.tuple;

import com.lighttrace.api.kwcag.KwcagCatalog.Item;
import com.lighttrace.api.kwcag.KwcagCatalog.ItemLink;
import com.lighttrace.api.kwcag.KwcagCatalog.Relation;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class KwcagCatalogTests {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final String STANDARD = """
			{ "standard": { "id": "KS X OT0003:2022", "name": "KWCAG 2.2", "version": "2.2", "revisedAt": "2022-12-28" },
			  "principles": [{ "id": "5", "name": "인식의 용이성", "guidelines": [
			    { "id": "5.1", "name": "대체 텍스트", "items": [
			      { "id": "5.1.1", "name": "적절한 대체 텍스트 제공", "requirement": "요구", "automatedScope": "범위" } ] },
			    { "id": "5.3", "name": "적응성", "items": [
			      { "id": "5.3.2", "name": "콘텐츠의 선형구조", "requirement": "요구", "automatedScope": null } ] } ] }] }
			""";

	private static KwcagCatalog of(String mapping) {
		return KwcagCatalog.of(JSON.readTree(STANDARD), JSON.readTree(mapping));
	}

	private static String mapping(String kwcag, String audits) {
		return """
				{ "revision": "2026-12-13", "kwcag": "%s", "lighthouse": "13.7.0", "axeCore": "4.14.1", "audits": %s }
				""".formatted(kwcag, audits);
	}

	@Test
	void loadsPackagedDataFromClasspath() {
		KwcagCatalog catalog = KwcagCatalog.load(JSON);

		assertThat(catalog.standard().id()).isEqualTo("KS X OT0003:2022");
		assertThat(catalog.standard().version()).isEqualTo("2.2");
		assertThat(catalog.mapping().kwcag()).isEqualTo("2.2");
		assertThat(catalog.principles()).hasSize(4);
		assertThat(catalog.principles().stream().flatMap(p -> p.guidelines().stream())).hasSize(14);
		List<Item> items = catalog.principles()
			.stream()
			.flatMap(p -> p.guidelines().stream())
			.flatMap(g -> g.items().stream())
			.toList();
		assertThat(items).hasSize(33);
		assertThat(items.getFirst().id()).isEqualTo("5.1.1");
		assertThat(items.getLast().id()).isEqualTo("8.2.1");
		assertThat(catalog.audit("image-alt")).hasValueSatisfying(a -> {
			assertThat(a.title()).isEqualTo("이미지의 대체 텍스트(`alt`) 제공");
			assertThat(a.items()).extracting(ItemLink::itemId, ItemLink::relation)
				.containsExactly(tuple("5.1.1", Relation.VIOLATION));
		});
		assertThat(catalog.audit("meta-viewport")).hasValueSatisfying(a -> {
			assertThat(a.items()).isEmpty();
			assertThat(a.note()).isNotBlank();
		});
		assertThat(catalog.audit("no-such-audit")).isEmpty();
	}

	@Test
	void readsItemsInSourceOrder() {
		KwcagCatalog catalog = of(mapping("2.2", """
				{ "image-alt": { "title": "대체 텍스트", "axeTags": ["wcag2a"],
				    "items": [{ "id": "5.1.1", "relation": "violation", "basis": "WCAG 1.1.1" }] },
				  "visual-order-follows-dom": { "title": "순서", "axeTags": null,
				    "items": [{ "id": "5.3.2", "relation": "related", "basis": "manual" }] } }
				"""));

		assertThat(catalog.principles().getFirst().guidelines()).extracting(KwcagCatalog.Guideline::id)
			.containsExactly("5.1", "5.3");
		assertThat(catalog.principles().getFirst().guidelines().get(1).items().getFirst().automatedScope()).isNull();
		assertThat(catalog.audit("visual-order-follows-dom").orElseThrow().items().getFirst().relation())
			.isEqualTo(Relation.RELATED);
	}

	@Test
	void comparesLighthouseMajorVersion() {
		KwcagCatalog catalog = KwcagCatalog.load(JSON);

		assertThat(catalog.matchesLighthouseMajor("13.7.0")).isTrue();
		assertThat(catalog.matchesLighthouseMajor("13.0.1")).isTrue();
		assertThat(catalog.matchesLighthouseMajor("12.8.2")).isFalse();
		assertThat(catalog.matchesLighthouseMajor("130.0.0")).isFalse();
		assertThat(catalog.matchesLighthouseMajor(null)).isFalse();
	}

	@Test
	void rejectsMappingToUnknownItem() {
		assertThatThrownBy(() -> of(mapping("2.2", """
				{ "image-alt": { "title": "대체 텍스트", "axeTags": [],
				    "items": [{ "id": "9.9.9", "relation": "violation", "basis": "?" }] } }
				""")))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("image-alt가 없는 검사항목 9.9.9");
	}

	@Test
	void rejectsMappingForOtherKwcagVersion() {
		assertThatThrownBy(() -> of(mapping("2.1", """
				{ "image-alt": { "title": "대체 텍스트", "axeTags": [],
				    "items": [{ "id": "5.1.1", "relation": "violation", "basis": "WCAG 1.1.1" }] } }
				""")))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("KWCAG 2.1");
	}

	@Test
	void reportsEveryProblemTogether() {
		assertThatThrownBy(() -> of(mapping("2.2", """
				{ "meta-viewport": { "title": "확대", "axeTags": [], "items": [] },
				  "tabindex": { "title": "", "axeTags": [],
				    "items": [{ "id": "5.1.1", "relation": "maybe", "basis": "?" }] } }
				""")))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("meta-viewport는 이은 검사항목이 없는데 이유(note)가 없습니다")
			.hasMessageContaining("tabindex의 relation이 violation·related가 아닙니다: maybe")
			.hasMessageContaining("audit tabindex에 title가 없습니다");
	}

	@Test
	void rejectsDuplicateItem() {
		JsonNode standard = JSON.readTree(STANDARD.replace("\"5.3.2\"", "\"5.1.1\""));

		assertThatThrownBy(() -> KwcagCatalog.of(standard, JSON.readTree(mapping("2.2", """
				{ "image-alt": { "title": "대체 텍스트", "axeTags": [],
				    "items": [{ "id": "5.1.1", "relation": "violation", "basis": "WCAG 1.1.1" }] } }
				"""))))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("검사항목 5.1.1가 두 번 나옵니다");
	}

}
