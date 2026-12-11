package com.lighttrace.api.common.security;

import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.stereotype.Component;

/** 사용자 한 명의 세션 전체. 세션의 principal 이름이 사용자 ID다 ({@link LoginUser}) */
@Component
public class UserSessions {

	private final FindByIndexNameSessionRepository<?> sessions;

	public UserSessions(FindByIndexNameSessionRepository<?> sessions) {
		this.sessions = sessions;
	}

	/** 그 사용자의 모든 기기에서 로그아웃시킨다 (탈퇴) */
	public void endAll(long userId) {
		sessions.findByPrincipalName(Long.toString(userId)).keySet().forEach(sessions::deleteById);
	}

}
