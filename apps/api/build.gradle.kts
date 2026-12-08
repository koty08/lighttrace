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
	testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// 단위 테스트(`test`)와 통합 테스트(`integrationTest`)를 JUnit 태그로 나눈다.
// Testcontainers처럼 Docker가 필요한 테스트에는 @Tag("integration")을 붙인다.
tasks.test {
	useJUnitPlatform {
		excludeTags("integration")
	}
}

val integrationTest = tasks.register<Test>("integrationTest") {
	description = "Runs integration tests tagged with @Tag(\"integration\")."
	group = LifecycleBasePlugin.VERIFICATION_GROUP
	testClassesDirs = sourceSets.test.get().output.classesDirs
	classpath = sourceSets.test.get().runtimeClasspath
	useJUnitPlatform {
		includeTags("integration")
	}
	// 통합 테스트가 아직 하나도 없어도 실패하지 않게 한다
	failOnNoDiscoveredTests = false
	shouldRunAfter(tasks.test)
}

tasks.check {
	dependsOn(integrationTest)
}
