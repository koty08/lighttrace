package com.lighttrace.api.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.service.AuditNotFoundException;
import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.url.HostResolver;
import com.lighttrace.api.common.url.UrlPolicyConfig;
import com.lighttrace.api.user.service.UserService;
import jakarta.servlet.http.Cookie;
import java.net.InetAddress;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * 로그인하지 않은 요청은 세션을 만들지 않고, CSRF는 web처럼 쿠키 값을 헤더로 보내 통과한다.
 *
 * <p>
 * spring-security-test의 {@code csrf()}는 공유 컨텍스트의 CsrfFilter 저장소를 세션 기반 테스트 저장소로 바꿔 끼워, 그 뒤의
 * 모든 요청이 세션을 만든다. 그래서 이 클래스는 {@code csrf()}를 쓰지 않고, 다른 테스트와 컨텍스트를 나누려고 속성 하나를 더 둔다.
 */
@WebMvcTest(properties = "lighttrace.test.context=anonymous-requests")
@Import(UrlPolicyConfig.class)
@WebSecuritySlice
class AnonymousRequestTests {

	private static final String JOB_ID = "01JF3K8Z5Q9X7V2M4N6P8R0T1W";

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private AuditService auditService;

	@MockitoBean
	private HostResolver hostResolver;

	@MockitoBean
	private UserService userService;

	@MockitoBean
	private UserSessions userSessions;

	@BeforeEach
	void resolvePublicAddress() throws Exception {
		given(hostResolver.resolve("example.com")).willReturn(List.of(InetAddress.getByName("93.184.215.14")));
	}

	@Test
	void readingDoesNotCreateSession() {
		given(auditService.get(JOB_ID)).willThrow(new AuditNotFoundException(JOB_ID));

		for (String uri : List.of("/api/v1/me", "/api/v1/auth/providers", "/api/v1/auth/csrf",
				"/api/v1/audits/" + JOB_ID)) {
			MvcTestResult result = mvc.get().uri(uri).exchange();
			assertThat(result.getRequest().getSession(false)).as(uri).isNull();
		}
	}

	@Test
	void postWithCookieTokenInHeaderPassesCsrfWithoutSession() {
		given(auditService.request(any(), any()))
			.willReturn(Audit.request(JOB_ID, "https://example.com", Instant.parse("2026-12-08T09:00:00Z")));
		Cookie token = mvc.get().uri("/api/v1/auth/csrf").exchange().getResponse().getCookie("XSRF-TOKEN");
		assertThat(token).isNotNull();

		MvcTestResult result = mvc.post()
			.uri("/api/v1/audits")
			.cookie(token)
			.header("X-XSRF-TOKEN", token.getValue())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}")
			.exchange();

		assertThat(result).hasStatus(HttpStatus.ACCEPTED);
		assertThat(result.getRequest().getSession(false)).isNull();
	}

	@Test
	void postWithHeaderNotMatchingCookieIsForbidden() {
		Cookie token = mvc.get().uri("/api/v1/auth/csrf").exchange().getResponse().getCookie("XSRF-TOKEN");

		var result = mvc.post()
			.uri("/api/v1/audits")
			.cookie(token)
			.header("X-XSRF-TOKEN", "forged")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}");

		assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
	}

}
