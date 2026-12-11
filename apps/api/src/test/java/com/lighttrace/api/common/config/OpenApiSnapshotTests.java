package com.lighttrace.api.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.security.UserSessions;
import com.lighttrace.api.common.security.WebSecuritySlice;
import com.lighttrace.api.common.url.HostResolver;
import com.lighttrace.api.common.url.UrlPolicyConfig;
import com.lighttrace.api.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.configuration.SpringDocSpecPropertiesConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.MultipleOpenApiSupportConfiguration;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.json.JsonMapper;

/**
 * 컨트롤러와 springdoc만 띄워 OpenAPI 문서를 만들고 {@code apps/api/openapi.json}과 맞춘다 ({@link OpenApiSnapshot}). Docker
 * 없이 {@code ./gradlew test}에서 돌아서, 응답 DTO를 바꾸고 테스트를 돌리면 문서 파일이 갱신된다. 전체 앱의 문서가 같은지는
 * {@link OpenApiDocsTests}가 확인한다.
 */
@WebMvcTest
@ImportAutoConfiguration({ SpringDocConfiguration.class, SpringDocConfigProperties.class,
		SpringDocSpecPropertiesConfiguration.class, SpringDocWebMvcConfiguration.class,
		MultipleOpenApiSupportConfiguration.class })
@Import({ OpenApiConfig.class, UrlPolicyConfig.class })
@WebSecuritySlice
class OpenApiSnapshotTests {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JsonMapper jsonMapper;

	@MockitoBean
	private AuditService auditService;

	@MockitoBean
	private HostResolver hostResolver;

	@MockitoBean
	private UserService userService;

	@MockitoBean
	private UserSessions userSessions;

	@Test
	void committedOpenApiDocumentMatchesControllers() {
		var result = mvc.get().uri("/v3/api-docs").exchange();
		assertThat(result).hasStatusOk();

		OpenApiSnapshot.update(jsonMapper.readTree(result.getResponse().getContentAsByteArray()));
	}

}
