package com.lighttrace.api.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import com.lighttrace.api.common.security.LoginUser;
import com.lighttrace.api.user.domain.AppUser;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.util.ReflectionTestUtils;

class LoginUserServiceTests {

	private final UserService userService = mock(UserService.class);

	@Test
	void githubUserIsRegisteredByNumericIdAndPrincipalKeepsOnlyOurIdAndName() {
		givenUser(7L, "홍길동");
		var service = service(Map.of("id", 583231, "login", "octocat", "name", "홍길동", "email", "o@example.com"),
				"id");

		OAuth2User principal = service.loadUser(request(CommonOAuth2Provider.GITHUB, "github"));

		then(userService).should().loginOrRegister("github", "583231", "홍길동");
		assertThat(principal.getName()).isEqualTo("7");
		assertThat(principal.getAttributes()).containsOnlyKeys(LoginUser.USER_ID, LoginUser.NAME);
		assertThat(LoginUser.userId(new TestingAuthenticationToken(
				principal, null, "ROLE_USER"))).isEqualTo(7L);
	}

	@Test
	void githubUserWithoutNameUsesLogin() {
		givenUser(7L, "octocat");
		Map<String, Object> attributes = new LinkedHashMap<>();
		attributes.put("id", 583231);
		attributes.put("login", "octocat");
		attributes.put("name", null);

		service(attributes, "id").loadUser(request(CommonOAuth2Provider.GITHUB, "github"));

		then(userService).should().loginOrRegister("github", "583231", "octocat");
	}

	@Test
	void googleUserIsRegisteredBySub() {
		givenUser(8L, "Kim");
		var service = service(Map.of("sub", "1098765", "name", "Kim"), "sub");

		service.loadUser(request(CommonOAuth2Provider.GOOGLE, "google"));

		then(userService).should().loginOrRegister("google", "1098765", "Kim");
	}

	@Test
	void googleUserWithoutNameGetsPlaceholder() {
		givenUser(8L, "Google 사용자");

		service(Map.of("sub", "1098765"), "sub").loadUser(request(CommonOAuth2Provider.GOOGLE, "google"));

		then(userService).should().loginOrRegister("google", "1098765", "Google 사용자");
	}

	@Test
	void concurrentFirstLoginRetriesWithUserCreatedByOtherRequest() {
		AppUser user = AppUser.register("github", "583231", "홍길동", Instant.now());
		ReflectionTestUtils.setField(user, "id", 7L);
		given(userService.loginOrRegister("github", "583231", "홍길동"))
			.willThrow(new DataIntegrityViolationException("app_user_provider_subject_key"))
			.willReturn(user);

		OAuth2User principal = service(Map.of("id", 583231, "name", "홍길동"), "id")
			.loadUser(request(CommonOAuth2Provider.GITHUB, "github"));

		assertThat(principal.getName()).isEqualTo("7");
	}

	@Test
	void databaseErrorBecomesLoginFailure() {
		given(userService.loginOrRegister(anyString(), anyString(), anyString()))
			.willThrow(new DataAccessResourceFailureException("connection refused"));
		var service = service(Map.of("id", 583231, "name", "홍길동"), "id");

		// AuthenticationException이어야 실패 핸들러가 /login?error=oauth로 보낸다 (아니면 500)
		assertThatThrownBy(() -> service.loadUser(request(CommonOAuth2Provider.GITHUB, "github")))
			.isInstanceOf(OAuth2AuthenticationException.class);
	}

	@Test
	void userInfoWithoutSubjectFailsLogin() {
		var service = service(Map.of("login", "octocat"), "login");

		assertThatThrownBy(() -> service.loadUser(request(CommonOAuth2Provider.GITHUB, "github")))
			.isInstanceOf(OAuth2AuthenticationException.class);
		then(userService).shouldHaveNoInteractions();
	}

	private void givenUser(long id, String name) {
		AppUser user = AppUser.register("any", "any", name, Instant.now());
		ReflectionTestUtils.setField(user, "id", id);
		given(userService.loginOrRegister(anyString(), anyString(), anyString()))
			.willReturn(user);
	}

	private LoginUserService service(Map<String, Object> attributes, String nameKey) {
		return new LoginUserService(
				request -> new DefaultOAuth2User(AuthorityUtils.createAuthorityList("OAUTH2_USER"), attributes, nameKey),
				userService);
	}

	private static OAuth2UserRequest request(CommonOAuth2Provider provider, String registrationId) {
		ClientRegistration registration = provider.getBuilder(registrationId)
			.clientId("id")
			.clientSecret("secret")
			.build();
		var token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "token", Instant.now(),
				Instant.now().plusSeconds(60));
		return new OAuth2UserRequest(registration, token);
	}

}
