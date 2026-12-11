package com.lighttrace.api.common.security;

import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** {@link CurrentUserId} 파라미터를 채운다 */
class CurrentUserIdArgumentResolver implements HandlerMethodArgumentResolver {

	@Override
	public boolean supportsParameter(MethodParameter parameter) {
		return parameter.hasParameterAnnotation(CurrentUserId.class)
				&& (parameter.getParameterType() == long.class || parameter.getParameterType() == Long.class);
	}

	@Override
	public @Nullable Object resolveArgument(MethodParameter parameter, @Nullable ModelAndViewContainer mavContainer,
			NativeWebRequest webRequest, @Nullable WebDataBinderFactory binderFactory) {
		Long userId = LoginUser.userId(SecurityContextHolder.getContext().getAuthentication());
		if (userId == null && parameter.getParameterType() == long.class) {
			// 보안 설정이 막지 못한 경로라도 401로 끝나게 한다 (ExceptionTranslationFilter → GlobalExceptionHandler)
			throw new AuthenticationCredentialsNotFoundException("로그인이 필요합니다");
		}
		return userId;
	}

}
