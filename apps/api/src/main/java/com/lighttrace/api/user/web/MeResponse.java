package com.lighttrace.api.user.web;

import com.lighttrace.api.common.security.LoginProvider;
import com.lighttrace.api.user.domain.AppUser;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "로그인한 사용자")
public record MeResponse(@Schema(description = "표시 이름. 공급자 쪽 이름을 따른다", example = "홍길동") String name,
		@Schema(description = "로그인한 공급자 ID", example = "github") String provider,
		@Schema(description = "로그인한 공급자 이름", example = "GitHub") String providerName) {

	static MeResponse from(AppUser user) {
		String providerName = LoginProvider.byId(user.getProvider())
			.map(LoginProvider::displayName)
			.orElse(user.getProvider());
		return new MeResponse(user.getDisplayName(), user.getProvider(), providerName);
	}

}
