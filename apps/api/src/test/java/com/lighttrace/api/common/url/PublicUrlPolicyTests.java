package com.lighttrace.api.common.url;

import static org.assertj.core.api.Assertions.assertThat;

import com.lighttrace.api.common.url.PublicUrlPolicy.Violation;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** worker의 url-guard 테스트와 같은 케이스를 쓴다 (apps/worker/test/url-guard.test.ts) */
class PublicUrlPolicyTests {

	/** DNS 대신 쓰는 이름 → 주소 표. 표에 없는 이름은 해석되지 않는다 (IP 리터럴은 그대로 돌려준다) */
	private static final Map<String, List<String>> DNS = Map.of("example.com", List.of("93.184.215.14"),
			"dual.example.com", List.of("93.184.215.14", "2606:2800:21f:cb07:6820:80da:af6b:8b2c"),
			"rebind.example.com", List.of("93.184.215.14", "10.0.0.5"), "internal.example.com",
			List.of("192.168.0.10"), "metadata.example.com", List.of("169.254.169.254"));

	private static final HostResolver FAKE_DNS = host -> {
		List<String> addresses = DNS.get(host);
		if (addresses == null) {
			// IPv4·IPv6 리터럴만 그대로 바꾸고(이때 InetAddress는 DNS를 조회하지 않는다), 나머지 이름은 해석되지 않는다
			if (!host.matches("[0-9.]+|[0-9a-f:.]*:[0-9a-f:.]*")) {
				throw new UnknownHostException(host);
			}
			addresses = List.of(host);
		}
		List<InetAddress> resolved = new ArrayList<>();
		for (String address : addresses) {
			resolved.add(InetAddress.getByName(address));
		}
		return resolved;
	};

	private final PublicUrlPolicy policy = new PublicUrlPolicy(FAKE_DNS, new UrlPolicyProperties(List.of()));

	@ParameterizedTest
	@ValueSource(strings = { "https://example.com", "http://example.com:8080/path?q=1", "HTTPS://EXAMPLE.COM.",
			"https://dual.example.com/", "http://93.184.215.14/", "http://[2606:2800:21f:cb07:6820:80da:af6b:8b2c]/" })
	void allowsPublicAddresses(String url) {
		assertThat(policy.check(url)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "http://localhost/", "http://LOCALHOST.:8080/", "http://app.localhost/",
			"http://0.0.0.0/", "http://0.1.2.3/", "http://127.0.0.1/", "http://127.255.255.254/", "http://10.1.2.3/",
			"http://172.16.0.1/", "http://172.31.255.255/", "http://192.168.0.1/", "http://169.254.169.254/latest",
			"http://224.0.0.1/", "http://[::]/", "http://[::1]/", "http://[fc00::1]/", "http://[fd12:3456::1]/",
			"http://[fe80::1]/", "http://[ff02::1]/", "http://[::ffff:127.0.0.1]/", "http://[::ffff:a9fe:a9fe]/",
			"https://internal.example.com/", "https://metadata.example.com/", "https://rebind.example.com/" })
	void blocksLocalAndPrivateAddresses(String url) {
		assertThat(policy.check(url)).contains(Violation.BLOCKED_ADDRESS);
	}

	@ParameterizedTest
	@ValueSource(strings = { "http://172.15.255.255/", "http://172.32.0.0/", "http://192.169.0.1/",
			"http://11.0.0.1/", "http://169.255.0.1/" })
	void allowsAddressesJustOutsideBlockedRanges(String url) {
		assertThat(policy.check(url)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "ftp://example.com/", "file:///etc/passwd", "javascript:alert(1)", "example.com",
			"http://", "http://exa mple.com/" })
	void rejectsNonHttpUrls(String url) {
		assertThat(policy.check(url)).contains(Violation.INVALID_URL);
	}

	@Test
	void rejectsUnresolvableHost() {
		assertThat(policy.check("https://no-such-host.example/")).contains(Violation.UNRESOLVABLE_HOST);
	}

	@Test
	void allowedHostsSkipTheCheck() {
		PublicUrlPolicy allowing = new PublicUrlPolicy(FAKE_DNS, new UrlPolicyProperties(List.of("Target-Site")));

		assertThat(allowing.check("http://target-site/")).isEmpty();
		assertThat(allowing.check("http://TARGET-SITE./page")).isEmpty();
		assertThat(allowing.check("http://other-site/")).contains(Violation.UNRESOLVABLE_HOST);
	}

}
