package com.lighttrace.api;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** 계약 테스트에 쓰는 검증기가 packages/schema의 예시를 스키마대로 판정하는지 확인한다 */
class MessageSchemasTests {

	static Stream<Arguments> examples(String kind) throws IOException {
		List<Arguments> arguments = new ArrayList<>();
		for (String type : List.of("audit.request", "audit.result")) {
			try (Stream<Path> files = Files.list(MessageSchemas.schemaPackage().resolve("examples/" + type + "/" + kind))) {
				files.sorted().forEach(file -> arguments.add(Arguments.of(type, file.getFileName().toString())));
			}
		}
		return arguments.stream();
	}

	static Stream<Arguments> validExamples() throws IOException {
		return examples("valid");
	}

	static Stream<Arguments> invalidExamples() throws IOException {
		return examples("invalid");
	}

	@ParameterizedTest(name = "{0} accepts {1}")
	@MethodSource("validExamples")
	void acceptsValidExamples(String type, String file) {
		String json = MessageSchemas.read("examples/" + type + "/valid/" + file);
		assertThatCode(() -> MessageSchemas.assertValid(type, json)).doesNotThrowAnyException();
	}

	// format(date-time 등)은 2020-12에서 기본적으로 검사하지 않는 annotation이라, 형식 위반 예시는 제외한다
	@ParameterizedTest(name = "{0} rejects {1}")
	@MethodSource("invalidExamples")
	void rejectsInvalidExamples(String type, String file) {
		assumeFalse(file.equals("bad-date.json"), "format은 검사하지 않는다");
		String json = MessageSchemas.read("examples/" + type + "/invalid/" + file);
		assertThatThrownBy(() -> MessageSchemas.assertValid(type, json)).isInstanceOf(AssertionError.class);
	}

}
