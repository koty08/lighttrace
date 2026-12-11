package com.lighttrace.api.common.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** 테스트에서 로그인한 요청을 만든다. OAuth 흐름을 거치지 않고 실제와 같은 principal({@link LoginUser})을 넣는다 */
public final class TestLogins {

	private TestLogins() {
	}

	public static RequestPostProcessor loginAs(long userId) {
		return oauth2Login().oauth2User(LoginUser.principal(userId, "테스트 사용자"));
	}

}
