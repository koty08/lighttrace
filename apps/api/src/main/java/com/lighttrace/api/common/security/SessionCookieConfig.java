package com.lighttrace.api.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.session.autoconfigure.DefaultCookieSerializerCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.SessionRepositoryFilter;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * SESSION 쿠키 정책. 로그인이 "마지막 요청 뒤 14일"(spring.session.timeout) 동안 유지되게 한다.
 *
 * <ul>
 * <li>쿠키 속성: HttpOnly, SameSite=Lax, Max-Age = 세션 유휴 만료. Secure는 HTTPS 요청이면 붙는다. Spring Boot는
 * server.servlet.session.cookie.*를 내장 서버로 뜰 때만 옮기고, MockMvc 테스트(WAR 배포로 판단)에서는 서블릿 컨텍스트의 쿠키 설정을
 * 써서 실행 환경마다 달라진다. 그래서 customizer로 직접 정한다(두 경우 모두 적용된다)</li>
 * <li>쿠키를 요청마다 다시 쓴다. Spring Session은 세션이 새로 생기거나 ID가 바뀔 때만 쿠키를 써서, 서버 쪽 만료는 요청마다 다시
 * 세는데 쿠키의 Max-Age는 로그인한 시점부터 센다. 그러면 매일 쓰는 사용자도 14일째에 로그아웃된다</li>
 * </ul>
 * Spring Session이 없는 {@code @WebMvcTest} 슬라이스에는 뜨지 않는다.
 */
@Configuration(proxyBeanMethods = false)
class SessionCookieConfig {

	@Bean
	DefaultCookieSerializerCustomizer sessionCookiePolicy(@Value("${spring.session.timeout}") Duration sessionTimeout) {
		return serializer -> {
			serializer.setUseHttpOnlyCookie(true);
			serializer.setSameSite("Lax");
			serializer.setCookieMaxAge((int) sessionTimeout.toSeconds());
		};
	}

	@Bean
	FilterRegistrationBean<SessionCookieRefreshFilter> sessionCookieRefreshFilter(CookieSerializer cookieSerializer) {
		var registration = new FilterRegistrationBean<>(new SessionCookieRefreshFilter(cookieSerializer));
		// 세션을 찾는 SessionRepositoryFilter 바로 뒤, Spring Security보다 앞
		registration.setOrder(SessionRepositoryFilter.DEFAULT_ORDER + 1);
		return registration;
	}

	static class SessionCookieRefreshFilter extends OncePerRequestFilter {

		private final CookieSerializer cookieSerializer;

		SessionCookieRefreshFilter(CookieSerializer cookieSerializer) {
			this.cookieSerializer = cookieSerializer;
		}

		@Override
		protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
				throws ServletException, IOException {
			// 쿠키로 찾은 세션이 있을 때만 쓴다. 세션 쿠키가 없는 요청은 DB를 읽지 않는다.
			// 요청 중에 로그아웃하거나 세션 ID가 바뀌면 Spring Session이 나중에 같은 이름의 쿠키를 다시 써서 그쪽이 이긴다
			if (request.getRequestedSessionId() != null) {
				HttpSession session = request.getSession(false);
				if (session != null) {
					// Max-Age를 비워 두면 sessionCookiePolicy의 값이 들어간다
					cookieSerializer.writeCookieValue(new CookieSerializer.CookieValue(request, response, session.getId()));
				}
			}
			chain.doFilter(request, response);
		}

	}

}
