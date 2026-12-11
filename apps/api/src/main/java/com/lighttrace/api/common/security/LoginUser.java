package com.lighttrace.api.common.security;

import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * 로그인한 사용자의 principal. 세션에 직렬화되어 저장되므로 공급자 쪽 사용자 정보(이메일 등)를 버리고 우리 사용자 ID와 이름만 담는다.
 * principal 이름({@link OAuth2User#getName()})은 사용자 ID라서 Spring Session이 사용자별로 세션을 찾을 수 있다
 * ({@link UserSessions}).
 */
public final class LoginUser {

	/** principal 속성: app_user.id (Long) */
	public static final String USER_ID = "userId";

	/** principal 속성: 표시 이름 */
	public static final String NAME = "name";

	private LoginUser() {
	}

	public static OAuth2User principal(long userId, String name) {
		return new DefaultOAuth2User(AuthorityUtils.createAuthorityList("ROLE_USER"),
				Map.of(USER_ID, userId, NAME, name), USER_ID);
	}

	/** 로그인한 사용자의 ID. 로그인하지 않았으면 null */
	public static @Nullable Long userId(@Nullable Authentication authentication) {
		if (authentication != null && authentication.isAuthenticated()
				&& authentication.getPrincipal() instanceof OAuth2User user
				&& user.getAttribute(USER_ID) instanceof Number id) {
			return id.longValue();
		}
		return null;
	}

}
