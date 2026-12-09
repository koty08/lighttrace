package com.lighttrace.api.common.url;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

/** 호스트 이름을 IP 주소로 바꾼다. 테스트에서 DNS 없이 바꿔 끼우려고 분리했다 */
@FunctionalInterface
public interface HostResolver {

	/** IP 리터럴은 DNS 조회 없이 그대로 돌려준다. 해석할 수 없으면 UnknownHostException */
	List<InetAddress> resolve(String host) throws UnknownHostException;

	static HostResolver system() {
		return host -> List.of(InetAddress.getAllByName(host));
	}

}
