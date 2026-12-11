package com.lighttrace.api.user.service;

import com.lighttrace.api.common.security.LoginProvider;
import com.lighttrace.api.common.security.LoginUser;
import com.lighttrace.api.user.domain.AppUser;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

/**
 * OAuth 로그인에서 공급자의 사용자 정보를 받아 우리 사용자로 바꾼다. 처음 보는 사용자면 만들고(가입), 세션에는 우리 사용자 ID와 이름만
 * 담은 principal을 둔다 ({@link LoginUser}).
 */
@Service
public class LoginUserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

	private static final Logger log = LoggerFactory.getLogger(LoginUserService.class);

	private final OAuth2UserService<OAuth2UserRequest, OAuth2User> userInfo;

	private final UserService userService;

	@Autowired
	public LoginUserService(UserService userService) {
		this(new DefaultOAuth2UserService(), userService);
	}

	LoginUserService(OAuth2UserService<OAuth2UserRequest, OAuth2User> userInfo, UserService userService) {
		this.userInfo = userInfo;
		this.userService = userService;
	}

	@Override
	public OAuth2User loadUser(OAuth2UserRequest request) {
		String registrationId = request.getClientRegistration().getRegistrationId();
		LoginProvider provider = LoginProvider.byId(registrationId)
			.orElseThrow(() -> invalid("알 수 없는 로그인 공급자: " + registrationId));
		Map<String, Object> attributes = userInfo.loadUser(request).getAttributes();
		String subject = provider.subject(attributes);
		if (subject == null) {
			throw invalid(provider.displayName() + " 사용자 정보에 고유 ID가 없습니다");
		}
		AppUser user = loginOrRegister(provider, subject, provider.displayName(attributes));
		return LoginUser.principal(user.getId(), user.getDisplayName());
	}

	/**
	 * DB 오류를 로그인 실패로 바꿔 web 로그인 화면(/login?error=oauth)으로 돌려보낸다. 바꾸지 않으면 OAuth 콜백이 500 오류
	 * 화면으로 끝난다. 처음 로그인하는 사람이 두 탭에서 동시에 들어와 고유 키가 겹치면, 먼저 만든 사용자로 한 번 더 시도한다
	 */
	private AppUser loginOrRegister(LoginProvider provider, String subject, String displayName) {
		try {
			try {
				return userService.loginOrRegister(provider.id(), subject, displayName);
			}
			catch (DataIntegrityViolationException e) {
				return userService.loginOrRegister(provider.id(), subject, displayName);
			}
		}
		catch (DataAccessException e) {
			log.warn("로그인 중 사용자를 저장하지 못했습니다: {}", provider.id(), e);
			throw new OAuth2AuthenticationException(new OAuth2Error(OAuth2ErrorCodes.SERVER_ERROR), e);
		}
	}

	private static OAuth2AuthenticationException invalid(String message) {
		return new OAuth2AuthenticationException(new OAuth2Error("invalid_user_info", message, null), message);
	}

}
