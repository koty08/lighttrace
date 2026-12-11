package com.lighttrace.api.user.web;

import com.lighttrace.api.common.security.CurrentUserId;
import com.lighttrace.api.common.security.UserSessions;
import com.lighttrace.api.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "me", description = "로그인한 사용자")
@RestController
@RequestMapping("/api/v1/me")
class MeController {

	private final UserService userService;

	private final UserSessions userSessions;

	MeController(UserService userService, UserSessions userSessions) {
		this.userService = userService;
		this.userSessions = userSessions;
	}

	@Operation(summary = "내 정보", description = "로그인했는지 확인할 때도 쓴다. 로그인하지 않았으면 401")
	@ApiResponse(responseCode = "200", description = "로그인한 사용자")
	@ApiResponse(responseCode = "401", description = "로그인하지 않음",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@GetMapping
	MeResponse me(@CurrentUserId long userId) {
		return MeResponse.from(userService.get(userId));
	}

	@Operation(summary = "탈퇴",
			description = "계정을 지우고 모든 기기에서 로그아웃한다. 내가 요청한 측정은 주인 없는 측정으로 남아 리포트 링크가 계속 열린다.")
	@ApiResponse(responseCode = "204", description = "탈퇴함")
	@ApiResponse(responseCode = "401", description = "로그인하지 않음",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@DeleteMapping
	ResponseEntity<Void> withdraw(@CurrentUserId long userId, Authentication authentication,
			HttpServletRequest request, HttpServletResponse response) {
		// 세션을 먼저 끝낸다. 사용자만 지워지고 세션이 남으면, 그 세션의 요청이 없는 사용자를 가리킨다.
		// 그 사이에 다른 기기에서 로그인을 마쳐 생긴 세션이 있을 수 있어, 지운 뒤에 한 번 더 끝낸다
		userSessions.endAll(userId);
		userService.withdraw(userId);
		userSessions.endAll(userId);
		new SecurityContextLogoutHandler().logout(request, response, authentication);
		return ResponseEntity.noContent().build();
	}

}
