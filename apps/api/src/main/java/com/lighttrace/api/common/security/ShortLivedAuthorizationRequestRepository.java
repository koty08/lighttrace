package com.lighttrace.api.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * OAuth 인가 요청을 세션에 두는 기본 저장소에, 그 세션의 유휴 만료를 짧게 두는 일을 더한다 ({@link LoginAttempts}).
 * /oauth2/authorization/{provider}를 바로 부른 경우도 여기를 지난다.
 */
class ShortLivedAuthorizationRequestRepository implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

	private final HttpSessionOAuth2AuthorizationRequestRepository delegate = new HttpSessionOAuth2AuthorizationRequestRepository();

	@Override
	public @Nullable OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
		return delegate.loadAuthorizationRequest(request);
	}

	@Override
	public void saveAuthorizationRequest(@Nullable OAuth2AuthorizationRequest authorizationRequest,
			HttpServletRequest request, HttpServletResponse response) {
		delegate.saveAuthorizationRequest(authorizationRequest, request, response);
		if (authorizationRequest != null) {
			LoginAttempts.shortenUnlessLoggedIn(request.getSession());
		}
	}

	@Override
	public @Nullable OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request,
			HttpServletResponse response) {
		return delegate.removeAuthorizationRequest(request, response);
	}

}
