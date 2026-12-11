package com.lighttrace.api.common.security;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/**
 * 키가 설정된 로그인 공급자의 OAuth client 목록. Spring Boot의 기본 저장소는 등록이 하나도 없으면 만들어지지 않고
 * (oauth2Login이 실패한다), 빈 client-id를 주면 뜨지 않아서 직접 둔다.
 */
public class LoginClients implements ClientRegistrationRepository, Iterable<ClientRegistration> {

	private final Map<String, ClientRegistration> registrations = new LinkedHashMap<>();

	private final List<LoginProvider> providers;

	public LoginClients(AuthProperties properties) {
		for (LoginProvider provider : LoginProvider.values()) {
			AuthProperties.Client client = properties.clients().get(provider.id());
			if (client != null && client.configured()) {
				registrations.put(provider.id(), provider.registration()
					.clientId(client.clientId())
					.clientSecret(client.clientSecret())
					.build());
			}
		}
		this.providers = registrations.keySet().stream().map(id -> LoginProvider.byId(id).orElseThrow()).toList();
	}

	/** 로그인할 수 있는 공급자 (GitHub, Google 순) */
	public List<LoginProvider> providers() {
		return providers;
	}

	public boolean isConfigured(String registrationId) {
		return registrations.containsKey(registrationId);
	}

	@Override
	public @Nullable ClientRegistration findByRegistrationId(String registrationId) {
		return registrations.get(registrationId);
	}

	@Override
	public Iterator<ClientRegistration> iterator() {
		return registrations.values().iterator();
	}

}
