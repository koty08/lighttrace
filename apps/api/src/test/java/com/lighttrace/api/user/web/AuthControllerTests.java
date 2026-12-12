package com.lighttrace.api.user.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.lighttrace.api.common.security.TestLogins;
import com.lighttrace.api.common.security.WebSecuritySlice;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

// GitHub만 키가 있고 Google은 없다. 개발자의 apps/api/.env에 Google 키가 있어도 비워 둔다
@WebMvcTest(controllers = AuthController.class,
		properties = { "lighttrace.auth.clients.github.client-id=github-client",
				"lighttrace.auth.clients.github.client-secret=github-secret", "lighttrace.auth.clients.google.client-id=",
				"lighttrace.auth.clients.google.client-secret=" })
@WebSecuritySlice
class AuthControllerTests {

	@Autowired
	private MockMvcTester mvc;

	@Test
	void providersListsOnlyConfiguredOnes() {
		var result = mvc.get().uri("/api/v1/auth/providers");

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().isEqualTo("[{\"id\": \"github\", \"name\": \"GitHub\"}]");
	}

	@Test
	void loginRemembersRedirectAndGoesToAuthorization() {
		var result = mvc.get().uri("/api/v1/auth/login/github?redirect=/audits/01JF3K8Z5Q9X7V2M4N6P8R0T1W").exchange();

		assertThat(result).hasStatus(HttpStatus.FOUND).hasHeader("Location", "/oauth2/authorization/github");
		assertThat(result.getRequest().getSession(false).getAttribute(
				"com.lighttrace.api.common.security.LoginRedirect"))
			.isEqualTo("/audits/01JF3K8Z5Q9X7V2M4N6P8R0T1W");
	}

	@Test
	void loginAttemptSessionExpiresSoonUntilLoginSucceeds() {
		var start = mvc.get().uri("/api/v1/auth/login/github").exchange();
		var authorize = mvc.get().uri("/oauth2/authorization/github").exchange();

		// 로그인을 끝내지 않은 세션이 14일 동안 남지 않는다. /oauth2/authorization을 바로 불러도 같다
		assertThat(start.getRequest().getSession(false).getMaxInactiveInterval()).isEqualTo(600);
		assertThat(authorize.getRequest().getSession(false).getMaxInactiveInterval()).isEqualTo(600);
	}

	@Test
	void loginStartKeepsTimeoutOfAlreadyLoggedInSession() {
		var result = mvc.get().uri("/api/v1/auth/login/github").with(TestLogins.loginAs(7)).exchange();

		assertThat(result.getRequest().getSession(false).getMaxInactiveInterval()).isNotEqualTo(600);
	}

	@Test
	void loginIgnoresRedirectToOtherOrigin() {
		var result = mvc.get().uri("/api/v1/auth/login/github?redirect=//evil.example/").exchange();

		assertThat(result).hasStatus(HttpStatus.FOUND).hasHeader("Location", "/oauth2/authorization/github");
		assertThat(result.getRequest().getSession(false).getAttribute(
				"com.lighttrace.api.common.security.LoginRedirect"))
			.isNull();
	}

	@Test
	void loginWithUnconfiguredProviderGoesBackToLoginPage() {
		var result = mvc.get().uri("/api/v1/auth/login/google").exchange();

		assertThat(result).hasStatus(HttpStatus.FOUND).hasHeader("Location", "/login?error=unavailable");
		assertThat(result.getRequest().getSession(false)).isNull();
	}

	@Test
	void loginWithUnconfiguredProviderKeepsWhereToReturn() {
		var result = mvc.get().uri("/api/v1/auth/login/google?redirect={redirect}", "/audits/01JF3K?category=performance")
			.exchange();

		assertThat(result).hasStatus(HttpStatus.FOUND)
			.hasHeader("Location", "/login?error=unavailable&redirect=%2Faudits%2F01JF3K%3Fcategory%3Dperformance");
	}

	@Test
	void authorizationRedirectsToGithubWithCallbackOnSameOrigin() {
		var result = mvc.get().uri("http://localhost:5173/oauth2/authorization/github").exchange();

		assertThat(result).hasStatus(HttpStatus.FOUND);
		assertThat(result.getResponse().getRedirectedUrl()).startsWith("https://github.com/login/oauth/authorize")
			.contains("client_id=github-client")
			.contains("redirect_uri=http://localhost:5173/login/oauth2/code/github");
	}

	@Test
	void csrfEndpointSetsReadableTokenCookie() {
		var result = mvc.get().uri("/api/v1/auth/csrf").exchange();

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		var cookie = result.getResponse().getCookie("XSRF-TOKEN");
		assertThat(cookie).isNotNull();
		// web이 읽어 헤더로 보내야 하므로 HttpOnly가 아니다
		assertThat(cookie.isHttpOnly()).isFalse();
	}

	@Test
	void logoutReturnsNoContent() {
		var result = mvc.post()
			.uri("/api/v1/auth/logout")
			.with(csrf());

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
	}

}
