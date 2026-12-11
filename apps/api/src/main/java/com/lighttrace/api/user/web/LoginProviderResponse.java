package com.lighttrace.api.user.web;

import com.lighttrace.api.common.security.LoginProvider;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "로그인할 수 있는 공급자")
public record LoginProviderResponse(
		@Schema(description = "공급자 ID. 로그인 시작 주소 /api/v1/auth/login/{id}에 쓴다", example = "github") String id,
		@Schema(description = "화면에 보여 줄 이름", example = "GitHub") String name) {

	static LoginProviderResponse from(LoginProvider provider) {
		return new LoginProviderResponse(provider.id(), provider.displayName());
	}

}
