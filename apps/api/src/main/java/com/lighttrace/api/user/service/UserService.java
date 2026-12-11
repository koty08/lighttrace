package com.lighttrace.api.user.service;

import com.lighttrace.api.user.domain.AppUser;
import com.lighttrace.api.user.repository.AppUserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

	private final AppUserRepository userRepository;

	public UserService(AppUserRepository userRepository) {
		this.userRepository = userRepository;
	}

	/** OAuth 로그인. 처음 보는 (공급자, 고유 ID)면 사용자를 만들고, 아니면 이름과 마지막 로그인 시각을 갱신한다 */
	@Transactional
	public AppUser loginOrRegister(String provider, String providerSubject, String displayName) {
		// PostgreSQL timestamptz는 마이크로초까지 저장하므로 저장 값과 같도록 맞춘다
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		return userRepository.findByProviderAndProviderSubject(provider, providerSubject).map(user -> {
			user.loggedIn(displayName, now);
			return user;
		}).orElseGet(() -> userRepository.save(AppUser.register(provider, providerSubject, displayName, now)));
	}

	@Transactional(readOnly = true)
	public AppUser get(long id) {
		return userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
	}

	/**
	 * 탈퇴. 사용자를 지운다. 그 사용자가 요청한 측정은 DB 외래 키(on delete set null)로 주인 없는 측정이 되어 리포트 링크가 계속
	 * 열린다. 세션은 호출한 쪽이 끝낸다
	 */
	@Transactional
	public void withdraw(long id) {
		userRepository.deleteById(id);
	}

}
