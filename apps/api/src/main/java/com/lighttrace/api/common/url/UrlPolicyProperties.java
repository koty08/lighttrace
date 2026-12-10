package com.lighttrace.api.common.url;

import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 측정 대상 URL 검사 설정.
 *
 * @param allowedHosts 검사를 건너뛰는 호스트 이름(대소문자 무시). 테스트에서 사설망 측정 대상을 허용할 때만 쓴다. 기본값은 빈
 * 목록이다
 */
@ConfigurationProperties("lighttrace.url-policy")
public record UrlPolicyProperties(List<String> allowedHosts) {

	public UrlPolicyProperties {
		allowedHosts = allowedHosts == null ? List.of()
				: allowedHosts.stream().map(host -> host.toLowerCase(Locale.ROOT)).toList();
	}

}
