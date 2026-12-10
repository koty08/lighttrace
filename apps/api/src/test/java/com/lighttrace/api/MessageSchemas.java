package com.lighttrace.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** packages/schema의 JSON Schema로 큐 메시지를 검증한다 (api와 worker 사이의 계약 테스트) */
public final class MessageSchemas {

	/** Gradle은 테스트를 apps/api에서 실행한다 */
	private static final Path SCHEMA_PACKAGE = Path.of("../../packages/schema").toAbsolutePath().normalize();

	private static final SchemaRegistry REGISTRY = SchemaRegistry
		.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

	private MessageSchemas() {
	}

	public static Path schemaPackage() {
		return SCHEMA_PACKAGE;
	}

	public static String read(String relativePath) {
		try {
			return Files.readString(SCHEMA_PACKAGE.resolve(relativePath));
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** @param messageType 예: "audit.request" */
	public static void assertValid(String messageType, String json) {
		Schema schema = REGISTRY.getSchema(read("schemas/" + messageType + ".v1.schema.json"));
		assertThat(schema.validate(json, InputFormat.JSON)).as("%s v1 schema errors for %s", messageType, json)
			.isEmpty();
	}

}
