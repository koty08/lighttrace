package com.lighttrace.api.common.config;

import com.lighttrace.api.common.security.CurrentUserId;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 문서를 web의 타입 생성(openapi-typescript)에 맞게 다듬는다.
 *
 * <p>
 * 응답 DTO(record)는 Jackson이 null까지 모든 필드를 내보내므로, 응답에서 참조되는 스키마의 모든 속성을 required로 표시한다.
 * null이 될 수 있는 필드는 필드 타입에 jspecify {@code @Nullable}을 달면 springdoc이 {@code type: [..., "null"]}로
 * 표시한다(application.yml의 {@code java-nullable-property-customizer}). 그래서 생성된 응답 타입은 {@code field: T} 또는
 * {@code field: T | null}이 된다. 요청 DTO는 Bean Validation이 정한 required를 그대로 둔다.
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

	private static final String SCHEMA_REF_PREFIX = "#/components/schemas/";

	static {
		// 로그인한 사용자 ID는 세션에서 오므로 요청 파라미터로 문서에 나오지 않게 한다
		SpringDocUtils.getConfig().addAnnotationsToIgnore(CurrentUserId.class);
	}

	/** null 필드를 내보내지 않는 Spring 스키마 (ProblemDetail은 NON_EMPTY로 직렬화된다) */
	private static final Set<String> OPTIONAL_PROPERTY_SCHEMAS = Set.of("ProblemDetail");

	@Bean
	OpenApiCustomizer requiredResponsePropertiesCustomizer() {
		return openApi -> {
			if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
				return;
			}
			Map<String, Schema> schemas = openApi.getComponents().getSchemas();
			for (String name : responseSchemaNames(openApi, schemas)) {
				Schema<?> schema = schemas.get(name);
				Map<String, Schema> properties = schema.getProperties();
				if (properties != null && !OPTIONAL_PROPERTY_SCHEMAS.contains(name)) {
					schema.setRequired(new ArrayList<>(properties.keySet()));
				}
				if (properties != null) {
					properties.values().forEach(OpenApiConfig::allowNullInEnum);
				}
			}
		};
	}

	/**
	 * null이 될 수 있는 enum 필드({@code type: [string, null]})의 enum에 null을 넣는다. springdoc은 type에만 null을 더해,
	 * JSON Schema로 응답을 검증하면 null 값이 enum에서 걸린다. 생성된 TS 타입은 그대로다({@code "A" | "B" | null}).
	 */
	@SuppressWarnings("unchecked")
	static void allowNullInEnum(Schema<?> property) {
		if (property.getTypes() != null && property.getTypes().contains("null") && property.getEnum() != null
				&& !property.getEnum().contains(null)) {
			((List<Object>) property.getEnum()).add(null);
		}
	}

	/** 로그아웃은 컨트롤러가 아니라 Spring Security 필터(SecurityConfig)가 처리하므로 문서에 직접 넣는다 */
	@Bean
	OpenApiCustomizer logoutEndpointCustomizer() {
		return openApi -> openApi.path("/api/v1/auth/logout",
				new PathItem().post(new Operation().addTagsItem("auth")
					.summary("로그아웃")
					.description("이 기기의 세션을 끝낸다. 로그인하지 않았어도 204다.")
					.operationId("logout")
					.responses(new ApiResponses().addApiResponse("204", new ApiResponse().description("로그아웃함")))));
	}

	/** 응답 본문에서 시작해 $ref를 따라 닿는 컴포넌트 스키마 이름 */
	static Set<String> responseSchemaNames(OpenAPI openApi, Map<String, Schema> schemas) {
		Deque<Schema> pending = new ArrayDeque<>();
		if (openApi.getPaths() != null) {
			for (PathItem path : openApi.getPaths().values()) {
				for (Operation operation : path.readOperations()) {
					if (operation.getResponses() == null) {
						continue;
					}
					for (ApiResponse response : operation.getResponses().values()) {
						Content content = response.getContent();
						if (content == null) {
							continue;
						}
						for (MediaType mediaType : content.values()) {
							if (mediaType.getSchema() != null) {
								pending.add(mediaType.getSchema());
							}
						}
					}
				}
			}
		}

		Set<String> names = new LinkedHashSet<>();
		while (!pending.isEmpty()) {
			Schema schema = pending.pop();
			String ref = schema.get$ref();
			if (ref != null && ref.startsWith(SCHEMA_REF_PREFIX)) {
				String name = ref.substring(SCHEMA_REF_PREFIX.length());
				if (names.add(name) && schemas.containsKey(name)) {
					pending.add(schemas.get(name));
				}
				continue;
			}
			pending.addAll(children(schema));
		}
		return names;
	}

	@SuppressWarnings("unchecked")
	private static List<Schema> children(Schema schema) {
		List<Schema> children = new ArrayList<>();
		if (schema.getProperties() != null) {
			children.addAll(schema.getProperties().values());
		}
		if (schema.getItems() != null) {
			children.add(schema.getItems());
		}
		if (schema.getAdditionalProperties() instanceof Schema<?> additional) {
			children.add(additional);
		}
		for (List<Schema> composed : Arrays.asList(schema.getAllOf(), schema.getOneOf(), schema.getAnyOf())) {
			if (composed != null) {
				children.addAll(composed);
			}
		}
		return children;
	}

}
