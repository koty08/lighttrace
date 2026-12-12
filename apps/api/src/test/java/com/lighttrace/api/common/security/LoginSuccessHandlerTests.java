package com.lighttrace.api.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

class LoginSuccessHandlerTests {

	private final SecurityConfig.LoginSuccessHandler handler = new SecurityConfig.LoginSuccessHandler(
			Duration.ofDays(14));

	@Test
	void redirectsToRememberedPath() throws Exception {
		var request = new MockHttpServletRequest();
		var session = new MockHttpSession();
		request.setSession(session);
		LoginRedirect.remember(session, "/audits/01JF3K8Z5Q9X7V2M4N6P8R0T1W?category=performance");
		var response = new MockHttpServletResponse();

		handler.onAuthenticationSuccess(request, response, new TestingAuthenticationToken("1", null));

		assertThat(response.getRedirectedUrl()).isEqualTo("/audits/01JF3K8Z5Q9X7V2M4N6P8R0T1W?category=performance");
		assertThat(session.getAttribute(LoginRedirect.SESSION_ATTRIBUTE)).isNull();
	}

	@Test
	void restoresSessionTimeoutShortenedAtLoginStart() throws Exception {
		var request = new MockHttpServletRequest();
		var session = new MockHttpSession();
		session.setMaxInactiveInterval((int) LoginAttempts.TIMEOUT.toSeconds());
		request.setSession(session);

		handler.onAuthenticationSuccess(request, new MockHttpServletResponse(),
				new TestingAuthenticationToken("1", null));

		assertThat(session.getMaxInactiveInterval()).isEqualTo((int) Duration.ofDays(14).toSeconds());
	}

	@Test
	void failedLoginGoesBackToLoginPageKeepingWhereToReturn() throws Exception {
		var request = new MockHttpServletRequest();
		var session = new MockHttpSession();
		request.setSession(session);
		LoginRedirect.remember(session, "/?url=https%3A%2F%2Fexample.com");
		var response = new MockHttpServletResponse();

		new SecurityConfig.LoginFailureHandler().onAuthenticationFailure(request, response,
				new OAuth2AuthenticationException("access_denied"));

		// 로그인 화면에서 다시 로그인하면 처음 가려던 곳으로 돌아간다
		assertThat(response.getRedirectedUrl())
			.isEqualTo("/login?error=oauth&redirect=%2F%3Furl%3Dhttps%253A%252F%252Fexample.com");
		assertThat(session.getAttribute(LoginRedirect.SESSION_ATTRIBUTE)).isNull();
	}

	@Test
	void failedLoginWithoutRememberedPathGoesBackToLoginPage() throws Exception {
		var response = new MockHttpServletResponse();

		new SecurityConfig.LoginFailureHandler().onAuthenticationFailure(new MockHttpServletRequest(), response,
				new OAuth2AuthenticationException("access_denied"));

		assertThat(response.getRedirectedUrl()).isEqualTo("/login?error=oauth");
	}

	@Test
	void redirectsHomeWithoutRememberedPath() throws Exception {
		var response = new MockHttpServletResponse();

		handler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
				new TestingAuthenticationToken("1", null));

		assertThat(response.getRedirectedUrl()).isEqualTo("/");
	}

}
