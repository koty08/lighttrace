package com.lighttrace.api.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 인증과 인가 (docs/architecture.md 4.11).
 *
 * <ul>
 * <li>GitHub·Google OAuth2 로그인, 세션은 Spring Session JDBC(PostgreSQL)에 두고 SESSION 쿠키로 유지한다</li>
 * <li>CSRF는 쿠키→헤더 방식이다: XSRF-TOKEN 쿠키 값을 X-XSRF-TOKEN 헤더로 보낸다 (web의 shared/api/client.ts)</li>
 * <li>미인증·거부는 로그인 페이지로 보내지 않고 ProblemDetail(401·403)로 답한다 (GlobalExceptionHandler)</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfig {


	static final String LOGOUT_URL = "/api/v1/auth/logout";

	@Bean
	LoginClients loginClients(AuthProperties properties) {
		return new LoginClients(properties);
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, LoginClients loginClients,
			OAuth2UserService<OAuth2UserRequest, OAuth2User> loginUserService,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver,
			@Value("${spring.session.timeout}") Duration sessionTimeout) {
		http.authorizeHttpRequests(requests -> requests
			// 리포트는 공유 링크로 누구나 연다. 측정 요청(POST)은 로그인이 필요하다
			.requestMatchers(HttpMethod.GET, "/api/v1/audits/**").permitAll()
			.requestMatchers("/api/v1/auth/**").permitAll()
			.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/actuator/health/**", "/error")
			.permitAll()
			.anyRequest()
			.authenticated())
			.csrf(csrf -> csrf.spa())
			.oauth2Login(login -> login.clientRegistrationRepository(loginClients)
				.authorizedClientRepository(new DiscardingAuthorizedClientRepository())
				.loginPage(LoginRedirect.LOGIN_PAGE)
				.authorizationEndpoint(
						authorization -> authorization.authorizationRequestRepository(new ShortLivedAuthorizationRequestRepository()))
				.userInfoEndpoint(userInfo -> userInfo.userService(loginUserService))
				.successHandler(new LoginSuccessHandler(sessionTimeout))
				.failureHandler(new LoginFailureHandler()))
			.logout(logout -> logout.logoutUrl(LOGOUT_URL)
				.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
			// 미인증 요청을 세션에 저장해 두지 않는다. 저장하면 로그인하지 않은 방문자마다 세션 행이 생긴다
			.requestCache(cache -> cache.requestCache(new NullRequestCache()))
			.exceptionHandling(exceptions -> exceptions
				.authenticationEntryPoint(
						(request, response, e) -> exceptionResolver.resolveException(request, response, null, e))
				.accessDeniedHandler(
						(request, response, e) -> exceptionResolver.resolveException(request, response, null, e)));
		return http.build();
	}

	/**
	 * 로그인을 시작할 때 짧게 둔 세션 만료({@link LoginAttempts})를 원래대로 되돌리고, 그때 둔 web 경로({@link LoginRedirect})로
	 * 돌려보낸다
	 */
	static class LoginSuccessHandler implements AuthenticationSuccessHandler {

		private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

		private final Duration sessionTimeout;

		LoginSuccessHandler(Duration sessionTimeout) {
			this.sessionTimeout = sessionTimeout;
		}

		@Override
		public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
				Authentication authentication) throws IOException {
			request.getSession().setMaxInactiveInterval((int) sessionTimeout.toSeconds());
			redirectStrategy.sendRedirect(request, response, LoginRedirect.consume(request));
		}

	}

	/**
	 * 로그인에 실패하면(공급자 화면에서 취소, 사용자 저장 실패 등) web 로그인 화면으로 ?error=oauth를 붙여 보낸다. 로그인을 시작할 때 둔 돌아갈
	 * 경로도 redirect로 붙여, 그 화면에서 다시 로그인하면 처음 가려던 곳으로 돌아간다
	 */
	static class LoginFailureHandler implements AuthenticationFailureHandler {

		private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

		@Override
		public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
				AuthenticationException exception) throws IOException {
			redirectStrategy.sendRedirect(request, response,
					LoginRedirect.loginPage("oauth", LoginRedirect.take(request)));
		}

	}

}
