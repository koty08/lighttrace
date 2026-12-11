package com.lighttrace.api.common.security;

import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 로그인을 시작할 때 만든 세션. 로그인을 끝내지 않은 세션(공급자 화면에서 취소, 로그인 시작 주소만 부르는 클라이언트)이 로그인 세션처럼
 * 14일 동안 남지 않도록 유휴 만료를 짧게 둔다. 로그인에 성공하면 {@link SecurityConfig}의 성공 핸들러가 원래 만료로 되돌린다.
 */
public final class LoginAttempts {

	/** 공급자 화면에서 로그인을 마치기까지 기다리는 시간 */
	static final Duration TIMEOUT = Duration.ofMinutes(10);

	private LoginAttempts() {
	}

	/** 로그인하지 않은 사람의 세션이면 유휴 만료를 짧게 한다. 이미 로그인한 세션은 그대로 둔다 */
	public static void shortenUnlessLoggedIn(HttpSession session) {
		if (LoginUser.userId(SecurityContextHolder.getContext().getAuthentication()) == null) {
			session.setMaxInactiveInterval((int) TIMEOUT.toSeconds());
		}
	}

}
