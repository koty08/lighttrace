package com.lighttrace.api.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class LoginClientsTests {

	@Test
	void registersOnlyProvidersWithBothKeys() {
		var clients = new LoginClients(new AuthProperties(Map.of("github", new AuthProperties.Client("id", "secret"),
				"google", new AuthProperties.Client("id", ""))));

		assertThat(clients.providers()).containsExactly(LoginProvider.GITHUB);
		assertThat(clients.isConfigured("github")).isTrue();
		assertThat(clients.isConfigured("google")).isFalse();
		assertThat(clients.findByRegistrationId("google")).isNull();
		var github = clients.findByRegistrationId("github");
		assertThat(github).isNotNull();
		assertThat(github.getClientId()).isEqualTo("id");
		assertThat(github.getRedirectUri()).isEqualTo("{baseUrl}/{action}/oauth2/code/{registrationId}");
	}

	@Test
	void googleAsksOnlyForProfileWithoutOpenId() {
		var clients = new LoginClients(
				new AuthProperties(Map.of("google", new AuthProperties.Client("id", "secret"))));

		// openid가 없으면 OIDC가 아니라 userinfo로 sub·name만 받고, 이메일은 요청하지 않는다
		assertThat(clients.findByRegistrationId("google").getScopes()).containsExactly("profile");
	}

	@Test
	void startsWithoutAnyProvider() {
		var clients = new LoginClients(new AuthProperties(null));

		assertThat(clients.providers()).isEmpty();
		assertThat(clients).isEmpty();
	}

}
