plugins {
	java
	id("org.springframework.boot") version "4.1.3"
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
	implementation("org.flywaydb:flyway-database-postgresql")
	implementation("com.github.f4b6a3:ulid-creator:5.2.4")
	// 3.2.0은 Spring Boot 4.1.x 기준 릴리스다 (3.2.1부터 4.2 기준)
	implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.0")
	runtimeOnly("org.postgresql:postgresql")

	testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-testcontainers")
	testImplementation("org.testcontainers:testcontainers-junit-jupiter")
	testImplementation("org.testcontainers:testcontainers-postgresql")
	testImplementation("org.testcontainers:testcontainers-rabbitmq")
	testImplementation("org.awaitility:awaitility")
	// 큐 메시지가 packages/schema의 JSON Schema를 따르는지 검증한다
	testImplementation("com.networknt:json-schema-validator:3.0.9")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// 단위 테스트(`test`)와 통합 테스트(`integrationTest`)를 JUnit 태그로 나눈다.
// Testcontainers처럼 Docker가 필요한 테스트에는 @Tag("integration")을 붙인다.
val repoRoot = rootDir.resolve("../..").normalize()

// 테스트가 읽는 레포의 다른 파일. 바뀌면 Gradle이 테스트를 다시 실행하도록 입력으로 선언한다
val schemaFiles = fileTree(repoRoot.resolve("packages/schema")) {
	include("schemas/**", "examples/**")
}

tasks.test {
	useJUnitPlatform {
		excludeTags("integration")
	}
	inputs.files(schemaFiles).withPropertyName("schemaFiles").withPathSensitivity(PathSensitivity.RELATIVE)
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
	failOnNoDiscoveredTests = false
	shouldRunAfter(tasks.test)
}

tasks.check {
	dependsOn(integrationTest)
}
