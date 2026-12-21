package com.lighttrace.api.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.lighttrace.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * web이 타입을 생성하는 OpenAPI 문서의 계약을 확인한다: 응답 스키마의 필드는 모두 required이고, null이 될 수 있는 필드만
 * {@code type: [..., "null"]}이며, 에러 응답은 ProblemDetail이다 ({@link OpenApiConfig}).
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiDocsTests {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Test
	void responsePropertiesAreRequiredAndOnlyNullableFieldsAcceptNull() {
		JsonNode schemas = docs().path("components").path("schemas");

		JsonNode deduction = schemas.path("DeductionResponse");
		assertThat(deduction.path("required").valueStream().map(JsonNode::asString))
			.containsExactlyInAnyOrder("id", "title", "score", "scoreDisplayMode", "weight", "deduction", "nodeCount",
					"displayValue", "kwcag");
		assertThat(deduction.path("properties").path("id").path("type").asString()).isEqualTo("string");
		assertThat(deduction.path("properties").path("deduction").path("type").valueStream().map(JsonNode::asString))
			.containsExactly("number", "null");

		// null이 될 수 있는 enum은 enum 값에도 null이 있다 (JSON Schema로 응답을 검증해도 걸리지 않게)
		assertThat(schemas.path("KwcagLinkResponse")
			.path("properties")
			.path("unmappedReason")
			.path("enum")
			.valueStream()
			.map(v -> v.isNull() ? null : v.asString())).containsExactly("NO_KWCAG_ITEM", "NOT_IN_MAPPING", null);

		JsonNode audit = schemas.path("AuditResponse");
		assertThat(audit.path("properties").path("status").path("type").asString()).isEqualTo("string");
		assertThat(audit.path("properties").path("measuredAt").path("type").valueStream().map(JsonNode::asString))
			.contains("null");
		assertThat(audit.path("properties").path("categories").path("type").asString()).isEqualTo("array");

		// Spring이 null 필드를 빼고 직렬화하는 ProblemDetail은 required로 바꾸지 않는다
		assertThat(schemas.path("ProblemDetail").has("required")).isFalse();
		// 요청 DTO는 Bean Validation(@NotBlank)이 정한 required 그대로다
		assertThat(schemas.path("CreateAuditRequest").path("required").valueStream().map(JsonNode::asString))
			.containsExactly("url");
	}

	@Test
	void fullApplicationDocumentMatchesCommittedSnapshot() {
		// OpenApiSnapshotTests(컨트롤러만 띄운 문서)가 갱신하는 파일이 전체 앱의 문서와도 같아야 한다. 여기서는 쓰지 않는다
		OpenApiSnapshot.assertMatches(docs());
	}

	@Test
	void errorResponsesAreProblemDetails() {
		JsonNode notFound = docs().path("paths")
			.path("/api/v1/audits/{id}")
			.path("get")
			.path("responses")
			.path("404")
			.path("content")
			.path("application/problem+json")
			.path("schema");

		assertThat(notFound.path("$ref").asString()).isEqualTo("#/components/schemas/ProblemDetail");
	}

	private JsonNode docs() {
		var result = mvc.get().uri("/v3/api-docs").exchange();
		assertThat(result).hasStatusOk();
		return jsonMapper.readTree(result.getResponse().getContentAsByteArray());
	}

}
