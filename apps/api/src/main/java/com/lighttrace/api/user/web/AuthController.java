package com.lighttrace.api.user.web;

import com.lighttrace.api.common.security.LoginAttempts;
import com.lighttrace.api.common.security.LoginClients;
import com.lighttrace.api.common.security.LoginRedirect;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@Tag(name = "auth", description = "로그인 (GitHub·Google OAuth)")
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

	/** 로그인을 시작할 수 없을 때 보내는 web 화면 */
	static final String UNAVAILABLE = "/login?error=unavailable";

	private final LoginClients loginClients;

	AuthController(LoginClients loginClients) {
		this.loginClients = loginClients;
	}

	@Operation(summary = "로그인 공급자 목록", description = "이 서버에 키가 설정되어 로그인할 수 있는 공급자. 없으면 빈 목록")
	@ApiResponse(responseCode = "200", description = "공급자 목록 (GitHub, Google 순)")
	@GetMapping("/providers")
	List<LoginProviderResponse> providers() {
		return loginClients.providers().stream().map(LoginProviderResponse::from).toList();
	}

	@Operation(summary = "로그인 시작",
			description = "브라우저가 이동하는 주소다(fetch로 부르지 않는다). 돌아갈 web 경로를 세션에 두고 공급자의 OAuth 인가 화면으로 보낸다. 로그인에 성공하면 그 경로로, 실패하면 /login?error=oauth로 돌아온다. 처음 로그인하는 사용자는 이때 만들어진다.")
	@ApiResponse(responseCode = "302",
			description = "공급자 인가 화면(/oauth2/authorization/{provider})으로 이동. 로그인할 수 없는 공급자면 /login?error=unavailable")
	@GetMapping("/login/{provider}")
	ResponseEntity<Void> login(@PathVariable String provider,
			@Parameter(description = "로그인 뒤 돌아갈 web 경로. 같은 출처의 경로(/로 시작)만 받고, 없거나 받을 수 없으면 /",
					example = "/audits/01JF3K8Z5Q9X7V2M4N6P8R0T1W") @RequestParam(required = false) @Nullable String redirect,
			HttpServletRequest request) {
		if (!loginClients.isConfigured(provider)) {
			return found(URI.create(UNAVAILABLE));
		}
		HttpSession session = request.getSession();
		LoginAttempts.shortenUnlessLoggedIn(session);
		LoginRedirect.remember(session, redirect);
		return found(UriComponentsBuilder.fromPath("/oauth2/authorization/{provider}").build(provider));
	}

	@Operation(summary = "CSRF 토큰 받기",
			description = "XSRF-TOKEN 쿠키를 내려 준다. 상태를 바꾸는 요청(POST·DELETE)에는 이 쿠키 값을 X-XSRF-TOKEN 헤더로 보낸다. 다른 api 응답도 쿠키를 내려 주므로, 쿠키가 아직 없을 때만 부른다.")
	@ApiResponse(responseCode = "204", description = "XSRF-TOKEN 쿠키를 설정함")
	@GetMapping("/csrf")
	ResponseEntity<Void> csrf(@Parameter(hidden = true) CsrfToken token) {
		// 지연 토큰을 읽어야 쿠키가 응답에 실린다
		token.getToken();
		return ResponseEntity.noContent().build();
	}

	private static ResponseEntity<Void> found(URI location) {
		return ResponseEntity.status(302).location(location).build();
	}

}
