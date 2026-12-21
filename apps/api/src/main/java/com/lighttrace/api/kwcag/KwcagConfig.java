package com.lighttrace.api.kwcag;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
class KwcagConfig {

	/** 뜰 때 한 번 읽는다. 데이터가 올바르지 않으면 api가 뜨지 않는다 */
	@Bean
	KwcagCatalog kwcagCatalog(JsonMapper jsonMapper) {
		return KwcagCatalog.load(jsonMapper);
	}

}
