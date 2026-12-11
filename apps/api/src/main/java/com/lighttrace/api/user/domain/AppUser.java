package com.lighttrace.api.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/**
 * 사용자. OAuth 로그인으로만 만들어지며(첫 로그인이 가입), 공급자 쪽 고유 ID와 표시 이름만 저장한다. 같은 사람이 다른 공급자로
 * 들어오면 다른 사용자다.
 */
@Entity
@Table(name = "app_user")
public class AppUser {

	/** display_name 컬럼 길이 */
	static final int DISPLAY_NAME_MAX = 255;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 32)
	private String provider;

	@Column(nullable = false)
	private String providerSubject;

	@Column(nullable = false)
	private String displayName;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant lastLoginAt;

	protected AppUser() {
	}

	private AppUser(String provider, String providerSubject, String displayName, Instant now) {
		this.provider = Objects.requireNonNull(provider);
		this.providerSubject = Objects.requireNonNull(providerSubject);
		this.displayName = fit(displayName);
		this.createdAt = Objects.requireNonNull(now);
		this.lastLoginAt = now;
	}

	public static AppUser register(String provider, String providerSubject, String displayName, Instant now) {
		return new AppUser(provider, providerSubject, displayName, now);
	}

	/** 다시 로그인했다. 공급자 쪽에서 바꾼 이름을 따라간다 */
	public void loggedIn(String displayName, Instant now) {
		this.displayName = fit(displayName);
		this.lastLoginAt = Objects.requireNonNull(now);
	}

	private static String fit(String displayName) {
		Objects.requireNonNull(displayName);
		return displayName.length() <= DISPLAY_NAME_MAX ? displayName : displayName.substring(0, DISPLAY_NAME_MAX);
	}

	public Long getId() {
		return id;
	}

	public String getProvider() {
		return provider;
	}

	public String getProviderSubject() {
		return providerSubject;
	}

	public String getDisplayName() {
		return displayName;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getLastLoginAt() {
		return lastLoginAt;
	}

}
