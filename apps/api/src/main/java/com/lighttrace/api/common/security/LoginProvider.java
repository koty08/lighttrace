package com.lighttrace.api.common.security;

import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;

/**
 * 로그인 공급자. 공급자 쪽 사용자 정보에서 고유 ID와 표시 이름을 꺼내는 방법도 여기에 둔다. 공급자를 늘리면 app_user의 provider
 * 값이 하나 늘 뿐 스키마는 그대로다.
 */
public enum LoginProvider {

	GITHUB("github", "GitHub") {
		@Override
		ClientRegistration.Builder registration() {
			// 기본 scope read:user. 공개 프로필만 받는다
			return CommonOAuth2Provider.GITHUB.getBuilder(id());
		}

		@Override
		public @Nullable String subject(Map<String, Object> attributes) {
			// login은 바꿀 수 있어 숫자 id를 쓴다
			Object id = attributes.get("id");
			return id == null ? null : id.toString();
		}

		@Override
		public String displayName(Map<String, Object> attributes) {
			String name = text(attributes, "name");
			if (name != null) {
				return name;
			}
			String login = text(attributes, "login");
			return login != null ? login : "GitHub 사용자";
		}
	},

	GOOGLE("google", "Google") {
		@Override
		ClientRegistration.Builder registration() {
			// openid·email 없이 profile만 요청한다. OIDC가 아니라 OAuth2 userinfo(sub, name)로 받는다
			return CommonOAuth2Provider.GOOGLE.getBuilder(id()).scope("profile");
		}

		@Override
		public @Nullable String subject(Map<String, Object> attributes) {
			return text(attributes, "sub");
		}

		@Override
		public String displayName(Map<String, Object> attributes) {
			String name = text(attributes, "name");
			return name != null ? name : "Google 사용자";
		}
	};

	private final String id;

	private final String displayName;

	LoginProvider(String id, String displayName) {
		this.id = id;
		this.displayName = displayName;
	}

	/** OAuth registration id. app_user.provider 값이고 콜백 주소 /login/oauth2/code/{id}에 들어간다 */
	public String id() {
		return id;
	}

	/** 화면에 보여 줄 공급자 이름 */
	public String displayName() {
		return displayName;
	}

	abstract ClientRegistration.Builder registration();

	/** 공급자 쪽 고유 ID. 없으면 null */
	public abstract @Nullable String subject(Map<String, Object> attributes);

	/** 표시 이름. 공급자가 이름을 주지 않으면 대신할 이름 */
	public abstract String displayName(Map<String, Object> attributes);

	public static Optional<LoginProvider> byId(String id) {
		for (LoginProvider provider : values()) {
			if (provider.id.equals(id)) {
				return Optional.of(provider);
			}
		}
		return Optional.empty();
	}

	private static @Nullable String text(Map<String, Object> attributes, String key) {
		Object value = attributes.get(key);
		return value instanceof String s && !s.isBlank() ? s.strip() : null;
	}

}
