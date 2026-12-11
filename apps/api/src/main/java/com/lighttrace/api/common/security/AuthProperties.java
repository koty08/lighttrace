package com.lighttrace.api.common.security;

import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 로그인 공급자 키. 키는 {@link LoginProvider#id()}다. client-id와 client-secret이 모두 있는 공급자만 로그인에 쓴다. 키가 하나도
 * 없어도 api는 뜨고, 로그인만 할 수 없다(테스트, 로그인이 필요 없는 로컬 실행).
 *
 * @param clients 공급자 id → 키 (application.yml에서 GITHUB_CLIENT_ID 같은 환경 변수로 채운다)
 */
@ConfigurationProperties("lighttrace.auth")
public record AuthProperties(Map<String, Client> clients) {

	public AuthProperties {
		clients = clients == null ? Map.of() : Map.copyOf(clients);
	}

	public record Client(@Nullable String clientId, @Nullable String clientSecret) {

		boolean configured() {
			return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
		}

	}

}
