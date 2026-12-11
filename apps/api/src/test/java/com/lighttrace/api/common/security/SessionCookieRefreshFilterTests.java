package com.lighttrace.api.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.session.web.http.CookieSerializer;

class SessionCookieRefreshFilterTests {

	private final CookieSerializer serializer = mock(CookieSerializer.class);

	private final SessionCookieConfig.SessionCookieRefreshFilter filter = new SessionCookieConfig.SessionCookieRefreshFilter(
			serializer);

	@Test
	void rewritesCookieOfExistingSession() throws Exception {
		var request = new MockHttpServletRequest();
		var session = new MockHttpSession(null, "session-1");
		request.setSession(session);
		request.setRequestedSessionId("session-1");
		var chain = new MockFilterChain();

		filter.doFilter(request, new MockHttpServletResponse(), chain);

		ArgumentCaptor<CookieSerializer.CookieValue> cookie = ArgumentCaptor.forClass(CookieSerializer.CookieValue.class);
		then(serializer).should().writeCookieValue(cookie.capture());
		assertThat(cookie.getValue().getCookieValue()).isEqualTo("session-1");
		// Max-Age는 비워 두어 쿠키 정책(sessionCookiePolicy)의 값이 들어가게 한다
		assertThat(cookie.getValue().getCookieMaxAge()).isEqualTo(-1);
		assertThat(chain.getRequest()).isSameAs(request);
	}

	@Test
	void writesNothingWithoutSessionCookie() throws Exception {
		var request = new MockHttpServletRequest();

		filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

		then(serializer).should(never()).writeCookieValue(any());
		// 세션을 찾지도 만들지도 않는다
		assertThat(request.getSession(false)).isNull();
	}

	@Test
	void writesNothingWhenRequestedSessionNoLongerExists() throws Exception {
		var request = new MockHttpServletRequest();
		request.setRequestedSessionId("expired");

		filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

		then(serializer).should(never()).writeCookieValue(any());
	}

}
