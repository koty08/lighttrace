package com.lighttrace.api.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;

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
	void redirectsHomeWithoutRememberedPath() throws Exception {
		var response = new MockHttpServletResponse();

		handler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
				new TestingAuthenticationToken("1", null));

		assertThat(response.getRedirectedUrl()).isEqualTo("/");
	}

}
