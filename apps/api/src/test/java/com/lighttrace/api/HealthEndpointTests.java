package com.lighttrace.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.lighttrace.api.common.security.TestLogins;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

// 헬스체크에 DB·RabbitMQ 상태가 포함되므로 실제 인프라를 띄워 확인한다
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HealthEndpointTests {

	@Autowired
	private MockMvcTester mvc;

	@Test
	void healthReturnsUp() {
		assertThat(mvc.get().uri("/actuator/health"))
				.hasStatusOk()
				.bodyJson()
				.extractingPath("$.status")
				.isEqualTo("UP");
	}

	@Test
	void livenessAndReadinessProbesAreExposed() {
		assertThat(mvc.get().uri("/actuator/health/liveness")).hasStatusOk();
		assertThat(mvc.get().uri("/actuator/health/readiness")).hasStatusOk();
	}

	@Test
	void otherActuatorEndpointsAreNotExposed() {
		// 로그인한 사용자에게도 없는 엔드포인트다. 로그인하지 않았으면 그 전에 401에서 막힌다
		assertThat(mvc.get().uri("/actuator/env").with(TestLogins.loginAs(1))).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(mvc.get().uri("/actuator/beans").with(TestLogins.loginAs(1))).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(mvc.get().uri("/actuator/env")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

}
