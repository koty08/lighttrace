package com.lighttrace.api.common.url;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 서버가 열어도 되는 공개 주소인지 검사한다 (SSRF 방어, docs/architecture.md 6절). worker도 측정 직전과 리다이렉트 후에 같은
 * 기준으로 다시 검사한다 (apps/worker/src/url/url-guard.ts).
 *
 * <p>
 * 호스트가 해석되는 주소 중 하나라도 아래 대역이면 막는다: 0.0.0.0/8, 127.0.0.0/8, 10.0.0.0/8, 172.16.0.0/12,
 * 192.168.0.0/16, 169.254.0.0/16, 멀티캐스트, ::, ::1, fc00::/7, fe80::/10. IPv4-mapped IPv6(::ffff:a.b.c.d)는
 * Java가 IPv4 주소로 바꿔 주므로 IPv4 기준으로 검사된다.
 */
public class PublicUrlPolicy {

	public enum Violation {

		INVALID_URL("http 또는 https 주소여야 합니다"),

		BLOCKED_ADDRESS("내부망이나 로컬 주소로 연결되는 주소는 측정할 수 없습니다"),

		UNRESOLVABLE_HOST("주소를 찾을 수 없습니다");

		private final String message;

		Violation(String message) {
			this.message = message;
		}

		public String message() {
			return message;
		}

	}

	private final HostResolver resolver;

	private final List<String> allowedHosts;

	public PublicUrlPolicy(HostResolver resolver, UrlPolicyProperties properties) {
		this.resolver = resolver;
		this.allowedHosts = properties.allowedHosts();
	}

	public Optional<Violation> check(String url) {
		String host = host(url);
		if (host == null) {
			return Optional.of(Violation.INVALID_URL);
		}
		if (allowedHosts.contains(host)) {
			return Optional.empty();
		}
		if (host.equals("localhost") || host.endsWith(".localhost")) {
			return Optional.of(Violation.BLOCKED_ADDRESS);
		}
		List<InetAddress> addresses;
		try {
			addresses = resolver.resolve(host);
		}
		catch (UnknownHostException e) {
			return Optional.of(Violation.UNRESOLVABLE_HOST);
		}
		if (addresses.isEmpty()) {
			return Optional.of(Violation.UNRESOLVABLE_HOST);
		}
		return addresses.stream().anyMatch(PublicUrlPolicy::isBlocked) ? Optional.of(Violation.BLOCKED_ADDRESS)
				: Optional.empty();
	}

	/** http/https URL의 호스트를 소문자로, IPv6 괄호와 끝의 점을 뗀 채 돌려준다. 그런 URL이 아니면 null */
	private static String host(String url) {
		URI uri;
		try {
			uri = new URI(url);
		}
		catch (URISyntaxException e) {
			return null;
		}
		String scheme = uri.getScheme();
		String host = uri.getHost();
		if (scheme == null || host == null) {
			return null;
		}
		scheme = scheme.toLowerCase(Locale.ROOT);
		if (!scheme.equals("http") && !scheme.equals("https")) {
			return null;
		}
		host = host.toLowerCase(Locale.ROOT);
		if (host.startsWith("[") && host.endsWith("]")) {
			host = host.substring(1, host.length() - 1);
		}
		if (host.endsWith(".")) {
			host = host.substring(0, host.length() - 1);
		}
		return host.isEmpty() ? null : host;
	}

	static boolean isBlocked(InetAddress address) {
		if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
				|| address.isSiteLocalAddress() || address.isMulticastAddress()) {
			return true;
		}
		byte[] bytes = address.getAddress();
		if (address instanceof Inet4Address) {
			// 0.0.0.0/8 ("이 네트워크". 0.0.0.0만 isAnyLocalAddress에 걸린다)
			return bytes[0] == 0;
		}
		if (address instanceof Inet6Address) {
			// fc00::/7 (unique local address)
			return (bytes[0] & 0xfe) == 0xfc;
		}
		return false;
	}

}
