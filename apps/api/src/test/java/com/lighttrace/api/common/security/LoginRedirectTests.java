package com.lighttrace.api.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

class LoginRedirectTests {

	@ParameterizedTest
	@ValueSource(strings = { "/", "/audits/01JF3K8Z5Q9X7V2M4N6P8R0T1W", "/audits/01JF3K?category=performance&open=lcp",
			"/login#top" })
	void acceptsSameOriginPaths(String path) {
		assertThat(LoginRedirect.sanitize(path)).isEqualTo(path);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "https://evil.example/", "//evil.example/", "/\\evil.example", "\\\\evil.example",
			"audits/1", "javascript:alert(1)", "/audits\r\nSet-Cookie: x=1", "/a\u0000b" })
	void rejectsOtherOriginsAndBrokenPaths(String path) {
		assertThat(LoginRedirect.sanitize(path)).isNull();
	}

	@Test
	void rejectsTooLongPath() {
		assertThat(LoginRedirect.sanitize("/" + "a".repeat(2048))).isNull();
	}

	@Test
	void consumeReturnsRememberedPathOnce() {
		var request = new MockHttpServletRequest();
		var session = new MockHttpSession();
		request.setSession(session);
		LoginRedirect.remember(session, "/audits/1");

		assertThat(LoginRedirect.consume(request)).isEqualTo("/audits/1");
		assertThat(LoginRedirect.consume(request)).isEqualTo("/");
	}

	@Test
	void rememberingRejectedPathClearsPreviousOne() {
		var request = new MockHttpServletRequest();
		var session = new MockHttpSession();
		request.setSession(session);
		LoginRedirect.remember(session, "/audits/1");
		LoginRedirect.remember(session, "//evil.example/");

		assertThat(LoginRedirect.consume(request)).isEqualTo("/");
	}

	@Test
	void consumeWithoutSessionGoesHome() {
		assertThat(LoginRedirect.consume(new MockHttpServletRequest())).isEqualTo("/");
	}

}
