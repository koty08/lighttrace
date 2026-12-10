package com.lighttrace.api.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.Separators;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * 커밋된 OpenAPI 문서 {@code apps/api/openapi.json}을 관리한다. web은 이 파일에서 타입을 생성한다
 * ({@code pnpm --filter @lighttrace/web gen:api}).
 *
 * <p>
 * 파일을 쓰는 곳은 {@link #update}({@link OpenApiSnapshotTests}) 하나다. 다른 테스트는 {@link #assertMatches}로 비교만 한다. 서버
 * 주소({@code servers})는 요청마다 달라지므로 빼고 저장한다.
 */
final class OpenApiSnapshot {

	/**
	 * Gradle이 시스템 속성으로 절대 경로를 넘긴다. 속성 없이 실행하면(IDE 등) 작업 디렉터리 기준이고, 파일이 없으면 만들지 않고 실패한다
	 */
	static final Path FILE = Path.of(System.getProperty("lighttrace.openapi-snapshot", "openapi.json"));

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private OpenApiSnapshot() {
	}

	/** 문서가 바뀌었으면 로컬에서는 파일을 다시 쓰고, CI(환경 변수 {@code CI=true})에서는 실패한다 */
	static void update(JsonNode docs) {
		ObjectNode actual = withoutServers(docs);
		if (actual.equals(committed())) {
			return;
		}
		if (isCi()) {
			fail("OpenAPI 문서가 커밋된 문서(%s)와 다릅니다. 로컬에서 ./gradlew test로 갱신한 뒤 web 타입(pnpm --filter @lighttrace/web gen:api)과 함께 커밋하세요",
					FILE.toAbsolutePath());
		}
		write(actual);
		assertThat(committed()).isEqualTo(actual);
	}

	/** 파일을 쓰지 않고 비교만 한다. 다르면 로컬에서도 실패한다 */
	static void assertMatches(JsonNode docs) {
		assertThat(withoutServers(docs))
			.as("이 문서가 %s와 다릅니다. ./gradlew test(OpenApiSnapshotTests)가 만드는 문서와 다르면 그 슬라이스에 빠진 설정이 있는지 확인하세요",
					FILE.toAbsolutePath())
			.isEqualTo(committed());
	}

	private static ObjectNode withoutServers(JsonNode docs) {
		ObjectNode copy = (ObjectNode) docs.deepCopy();
		copy.remove("servers");
		return copy;
	}

	private static JsonNode committed() {
		if (!Files.exists(FILE)) {
			fail("커밋된 OpenAPI 문서가 없습니다: %s. 작업 디렉터리가 apps/api인지 확인하세요", FILE.toAbsolutePath());
		}
		return JSON.readTree(read());
	}

	private static boolean isCi() {
		return "true".equalsIgnoreCase(System.getenv("CI"));
	}

	private static String read() {
		try {
			return Files.readString(FILE, StandardCharsets.UTF_8);
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void write(JsonNode docs) {
		// 운영체제와 관계없이 LF로, "키": 값 형식으로 쓴다
		DefaultPrettyPrinter printer = new DefaultPrettyPrinter()
			.withSeparators(Separators.createDefaultInstance().withObjectNameValueSpacing(Separators.Spacing.AFTER))
			.withObjectIndenter(new DefaultIndenter("  ", "\n"))
			.withArrayIndenter(new DefaultIndenter("  ", "\n"));
		try {
			Files.writeString(FILE, JSON.writer().with(printer).writeValueAsString(docs) + "\n", StandardCharsets.UTF_8);
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

}
