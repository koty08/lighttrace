package com.lighttrace.api.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OpenApiConfigTests {

	@Test
	void onlySchemasReachableFromResponsesBecomeFullyRequired() {
		OpenAPI openApi = new OpenAPI()
			.components(new Components()
				.addSchemas("CreateRequest",
						new ObjectSchema().addProperty("url", new StringSchema())
							.addProperty("note", new StringSchema())
							.required(List.of("url")))
				.addSchemas("Response",
						new ObjectSchema().addProperty("id", new StringSchema())
							.addProperty("items", new ArraySchema().items(ref("Item")))
							.addProperty("byKey", new MapSchema().additionalProperties(ref("Value"))))
				.addSchemas("Item", new ObjectSchema().addProperty("name", new StringSchema()))
				.addSchemas("Value", new ObjectSchema().addProperty("value", new StringSchema()))
				.addSchemas("ProblemDetail", new ObjectSchema().addProperty("detail", new StringSchema())))
			.paths(new Paths().addPathItem("/things",
					new PathItem().post(new Operation()
						.requestBody(new RequestBody().content(json(ref("CreateRequest"))))
						.responses(new ApiResponses().addApiResponse("200", new ApiResponse().content(json(ref("Response"))))
							.addApiResponse("400", new ApiResponse().content(json(ref("ProblemDetail"))))))));

		new OpenApiConfig().requiredResponsePropertiesCustomizer().customise(openApi);

		var schemas = openApi.getComponents().getSchemas();
		assertThat(schemas.get("Response").getRequired()).containsExactlyInAnyOrder("id", "items", "byKey");
		// 배열 항목과 맵 값으로 참조된 스키마도 응답의 일부다
		assertThat(schemas.get("Item").getRequired()).containsExactly("name");
		assertThat(schemas.get("Value").getRequired()).containsExactly("value");
		// 요청 DTO는 Bean Validation이 정한 required를 그대로 둔다
		assertThat(schemas.get("CreateRequest").getRequired()).containsExactly("url");
		// ProblemDetail은 null 필드를 빼고 직렬화되므로 바꾸지 않는다
		assertThat(schemas.get("ProblemDetail").getRequired()).isNull();
	}

	private static Schema<?> ref(String name) {
		return new Schema<>().$ref("#/components/schemas/" + name);
	}

	private static Content json(Schema<?> schema) {
		return new Content().addMediaType("application/json", new MediaType().schema(schema));
	}

	@Test
	void nullableEnumAcceptsNullInItsValues() {
		Schema<String> nullable = new Schema<>();
		nullable.setTypes(Set.of("string", "null"));
		nullable.setEnum(new ArrayList<>(List.of("NO_KWCAG_ITEM", "NOT_IN_MAPPING")));
		Schema<String> required = new Schema<>();
		required.setTypes(Set.of("string"));
		required.setEnum(new ArrayList<>(List.of("VIOLATION", "RELATED")));

		OpenApiConfig.allowNullInEnum(nullable);
		OpenApiConfig.allowNullInEnum(nullable);
		OpenApiConfig.allowNullInEnum(required);

		assertThat(nullable.getEnum()).containsExactly("NO_KWCAG_ITEM", "NOT_IN_MAPPING", null);
		assertThat(required.getEnum()).containsExactly("VIOLATION", "RELATED");
	}

}
