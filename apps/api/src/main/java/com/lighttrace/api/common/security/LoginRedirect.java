package com.lighttrace.api.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.jspecify.annotations.Nullable;

/**
 * 로그인을 마친 뒤 돌아갈 web 화면 경로. 로그인을 시작할 때 세션에 넣고, 로그인에 성공하면 꺼내 그리로 보낸다. 다른 사이트로 보내는
 * 열린 리다이렉트가 되지 않도록 같은 출처의 경로(/로 시작하고 //나 \가 없는 것)만 받는다.
 */
public final class LoginRedirect {

	static final String SESSION_ATTRIBUTE = LoginRedirect.class.getName();

	/** 경로가 없거나 받을 수 없을 때 가는 곳 (측정 요청 화면) */
	static final String DEFAULT_PATH = "/";

	private static final int MAX_LENGTH = 2048;

	private LoginRedirect() {
	}

	/** 같은 출처의 경로면 그대로, 아니면 null */
	public static @Nullable String sanitize(@Nullable String path) {
		if (path == null || path.isEmpty() || path.length() > MAX_LENGTH || path.charAt(0) != '/') {
			return null;
		}
		if (path.length() > 1 && path.charAt(1) == '/') {
			return null;
		}
		for (int i = 0; i < path.length(); i++) {
			char c = path.charAt(i);
			// 브라우저는 \를 /로 읽어 /\evil.example을 다른 호스트로 보낸다. 제어 문자는 헤더를 깨뜨린다
			if (c == '\\' || c < 0x20 || c == 0x7f) {
				return null;
			}
		}
		return path;
	}

	/** 돌아갈 경로를 세션에 둔다. 받을 수 없는 경로면 앞서 둔 것도 지운다 */
	public static void remember(HttpSession session, @Nullable String path) {
		String safe = sanitize(path);
		if (safe == null) {
			session.removeAttribute(SESSION_ATTRIBUTE);
		}
		else {
			session.setAttribute(SESSION_ATTRIBUTE, safe);
		}
	}

	/** 세션에 둔 경로를 꺼내고 지운다. 없으면 {@link #DEFAULT_PATH} */
	static String consume(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return DEFAULT_PATH;
		}
		Object path = session.getAttribute(SESSION_ATTRIBUTE);
		session.removeAttribute(SESSION_ATTRIBUTE);
		String safe = path instanceof String s ? sanitize(s) : null;
		return safe != null ? safe : DEFAULT_PATH;
	}

}
