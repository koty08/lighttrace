plugins {
	java
	id("org.springframework.boot") version "4.1.4"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "com.lighttrace"
version = "0.0.1-SNAPSHOT"
description = "LightTrace API server"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("org.springframework.boot:spring-boot-starter-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	implementation("org.springframework.boot:spring-boot-starter-amqp")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.springframework.boot:spring-boot-starter-security-oauth2-client")
	implementation("org.springframework.boot:spring-boot-starter-session-jdbc")
	implementation("org.flywaydb:flyway-database-postgresql")
	implementation("com.github.f4b6a3:ulid-creator:5.2.4")
	// 3.2.0은 Spring Boot 4.1.x 기준 릴리스다 (3.2.1부터 4.2 기준)
	implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.0")
	runtimeOnly("org.postgresql:postgresql")

	testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-security-test")
	testImplementation("org.springframework.boot:spring-boot-testcontainers")
	testImplementation("org.testcontainers:testcontainers-junit-jupiter")
	testImplementation("org.testcontainers:testcontainers-postgresql")
	testImplementation("org.testcontainers:testcontainers-rabbitmq")
	testImplementation("org.awaitility:awaitility")
	// 큐 메시지가 packages/schema의 JSON Schema를 따르는지 검증한다
	testImplementation("com.networknt:json-schema-validator:3.0.9")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// 테스트를 JUnit 태그로 세 갈래로 나눈다.
//   test            태그 없는 단위 테스트 (Docker 불필요)
//   integrationTest @Tag("integration"): Testcontainers로 PostgreSQL·RabbitMQ를 띄우는 테스트
//   e2eTest         @Tag("e2e"): 워커 이미지까지 띄워 실제 측정 흐름 전체를 확인하는 테스트
val repoRoot = rootDir.resolve("../..").normalize()

// KWCAG 검사항목 목록과 Lighthouse 접근성 audit 매핑(packages/kwcag, docs/architecture.md 4.12)을 리소스 kwcag/로 복사한다.
// from으로 선언한 폴더는 processResources의 입력이라, JSON을 고치면 다시 복사된다
tasks.processResources {
	from(repoRoot.resolve("packages/kwcag/data")) {
		include("*.json")
		into("kwcag")
	}
}

// 테스트가 읽는 레포의 다른 파일. 바뀌면 Gradle이 테스트를 다시 실행하도록 입력으로 선언한다
val schemaFiles = fileTree(repoRoot.resolve("packages/schema")) {
	include("schemas/**", "examples/**")
}
val workerFiles = fileTree(repoRoot) {
	include("apps/worker/**", "packages/schema/**", "packages/kwcag/package.json", "package.json", "pnpm-lock.yaml",
			"pnpm-workspace.yaml", "tsconfig.base.json", ".dockerignore")
	exclude("**/node_modules/**", "**/dist/**")
}

// web이 타입을 생성하는 OpenAPI 문서. OpenApiSnapshotTests가 로컬에서는 갱신하고 CI(CI=true)에서는 검사한다
val openApiSnapshot = layout.projectDirectory.file("openapi.json")
val ciMode = providers.environmentVariable("CI").orElse("")

tasks.test {
	useJUnitPlatform {
		excludeTags("integration", "e2e")
	}
	inputs.files(schemaFiles).withPropertyName("schemaFiles").withPathSensitivity(PathSensitivity.RELATIVE)
	inputs.files(openApiSnapshot).withPropertyName("openApiSnapshot").withPathSensitivity(PathSensitivity.RELATIVE)
	inputs.property("ci", ciMode)
	systemProperty("lighttrace.openapi-snapshot", openApiSnapshot.asFile.absolutePath)
}

val integrationTest = tasks.register<Test>("integrationTest") {
	description = "Runs integration tests tagged with @Tag(\"integration\")."
	group = LifecycleBasePlugin.VERIFICATION_GROUP
	testClassesDirs = sourceSets.test.get().output.classesDirs
	classpath = sourceSets.test.get().runtimeClasspath
	useJUnitPlatform {
		includeTags("integration")
	}
	inputs.files(schemaFiles).withPropertyName("schemaFiles").withPathSensitivity(PathSensitivity.RELATIVE)
	inputs.files(openApiSnapshot).withPropertyName("openApiSnapshot").withPathSensitivity(PathSensitivity.RELATIVE)
	inputs.property("ci", ciMode)
	systemProperty("lighttrace.openapi-snapshot", openApiSnapshot.asFile.absolutePath)
	failOnNoDiscoveredTests = false
	shouldRunAfter(tasks.test)
}

// 워커 이미지를 레포 루트 컨텍스트로 빌드한다. Docker CLI로 빌드해 .dockerignore와 레이어 캐시를 그대로 쓴다
val workerImage = "lighttrace-worker:e2e"
val buildWorkerImage = tasks.register<Exec>("buildWorkerImage") {
	description = "Builds the worker Docker image used by e2eTest."
	group = LifecycleBasePlugin.BUILD_GROUP
	workingDir = repoRoot
	commandLine("docker", "build", "-f", "apps/worker/Dockerfile", "-t", workerImage, ".")
}

val e2eTest = tasks.register<Test>("e2eTest") {
	description = "Runs end-to-end tests tagged with @Tag(\"e2e\") against a real worker container."
	group = LifecycleBasePlugin.VERIFICATION_GROUP
	testClassesDirs = sourceSets.test.get().output.classesDirs
	classpath = sourceSets.test.get().runtimeClasspath
	useJUnitPlatform {
		includeTags("e2e")
	}
	dependsOn(buildWorkerImage)
	// 이미지 빌드 결과는 Gradle이 추적하지 못하므로 worker 소스를 입력으로 둔다
	inputs.files(workerFiles).withPropertyName("workerFiles").withPathSensitivity(PathSensitivity.RELATIVE)
	systemProperty("lighttrace.e2e.worker-image", workerImage)
	failOnNoDiscoveredTests = false
	shouldRunAfter(integrationTest)
}

tasks.check {
	dependsOn(integrationTest, e2eTest)
}
