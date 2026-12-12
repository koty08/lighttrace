package com.lighttrace.api.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.lighttrace.api.audit.service.AuditNotFoundException;
import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.url.HostResolver;
import com.lighttrace.api.common.url.UrlPolicyConfig;
import com.lighttrace.api.user.service.UserService;
import jakarta.servlet.http.Cookie;
import java.net.InetAddress;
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
 * 로그인하지 않은 요청은 세션을 만들지 않고(거부될 때도), CSRF는 web처럼 쿠키 값을 헤더로 보내 통과한다.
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
		Cookie token = csrfCookie();

		// 로그아웃은 로그인하지 않아도 부를 수 있는 POST다
		MvcTestResult result = mvc.post()
			.uri("/api/v1/auth/logout")
			.cookie(token)
			.header("X-XSRF-TOKEN", token.getValue())
			.exchange();

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(result.getRequest().getSession(false)).isNull();
	}

	@Test
	void auditRequestWithoutLoginIsUnauthorizedWithoutSession() {
		Cookie token = csrfCookie();

		MvcTestResult result = mvc.post()
			.uri("/api/v1/audits")
			.cookie(token)
			.header("X-XSRF-TOKEN", token.getValue())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}")
			.exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(result.getRequest().getSession(false)).isNull();
		then(auditService).shouldHaveNoInteractions();
	}

	@Test
	void postWithHeaderNotMatchingCookieIsForbidden() {
		var result = mvc.post()
			.uri("/api/v1/auth/logout")
			.cookie(csrfCookie())
			.header("X-XSRF-TOKEN", "forged");

		assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
	}

	private Cookie csrfCookie() {
		Cookie token = mvc.get().uri("/api/v1/auth/csrf").exchange().getResponse().getCookie("XSRF-TOKEN");
		assertThat(token).isNotNull();
		return token;
	}

}
