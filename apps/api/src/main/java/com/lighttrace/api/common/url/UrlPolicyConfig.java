package com.lighttrace.api.common.url;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(UrlPolicyProperties.class)
public class UrlPolicyConfig {

	@Bean
	HostResolver hostResolver() {
		return HostResolver.system();
	}

	@Bean
	PublicUrlPolicy publicUrlPolicy(HostResolver hostResolver, UrlPolicyProperties properties) {
		return new PublicUrlPolicy(hostResolver, properties);
	}

}
