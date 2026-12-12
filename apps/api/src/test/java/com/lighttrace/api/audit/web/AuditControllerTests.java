package com.lighttrace.api.audit.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.service.AuditDetail;
import com.lighttrace.api.audit.service.AuditDetail.CategoryReport;
import com.lighttrace.api.audit.service.AuditDetail.Deduction;
import com.lighttrace.api.audit.service.AuditNotFoundException;
import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.audit.service.LighthouseAuditDetail;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Cell;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Contributor;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Heading;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.MetricContributors;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Node;
import com.lighttrace.api.audit.service.LighthouseAuditDetail.Table;
import com.lighttrace.api.audit.service.LighthouseAuditNotFoundException;
import com.lighttrace.api.common.security.TestLogins;
import com.lighttrace.api.common.security.WebSecuritySlice;
import com.lighttrace.api.common.url.HostResolver;
import com.lighttrace.api.common.url.UrlPolicyConfig;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(AuditController.class)
@Import(UrlPolicyConfig.class)
@WebSecuritySlice
class AuditControllerTests {

	private static final String JOB_ID = "01JF3K8Z5Q9X7V2M4N6P8R0T1W";

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private AuditService auditService;

	@MockitoBean
	private HostResolver hostResolver;

	@BeforeEach
	void resolvePublicAddress() throws Exception {
		given(hostResolver.resolve("example.com")).willReturn(List.of(InetAddress.getByName("93.184.215.14")));
	}

	@Test
	void createReturnsAcceptedWithLocation() {
		given(auditService.request("https://example.com", 7L))
			.willReturn(Audit.request(JOB_ID, "https://example.com", Instant.parse("2026-12-08T09:00:00Z"), 7L));

		var result = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(7))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}");

		assertThat(result).hasStatus(HttpStatus.ACCEPTED)
			.hasHeader("Location", "http://localhost/api/v1/audits/" + JOB_ID);
		assertThat(result).bodyJson().extractingPath("$.id").isEqualTo(JOB_ID);
		assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("PENDING");
		assertThat(result).bodyJson().extractingPath("$.scores").isNull();
	}

	@Test
	void createWithoutLoginIsUnauthorized() {
		var result = mvc.post()
			.uri("/api/v1/audits")
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}");

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("로그인이 필요합니다");
		then(auditService).shouldHaveNoInteractions();
	}

	@Test
	void createWithoutCsrfTokenIsForbidden() {
		var result = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(7))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://example.com\"}");

		assertThat(result).hasStatus(HttpStatus.FORBIDDEN).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(result).bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("요청을 확인하지 못했습니다. 페이지를 새로 고친 뒤 다시 시도해 주세요");
		then(auditService).shouldHaveNoInteractions();
	}

	@Test
	void createRejectsNonHttpUrl() {
		var result = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(7))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"ftp://example.com\"}");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
			.hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(result).bodyJson().extractingPath("$.errors.url").isEqualTo("http 또는 https 주소여야 합니다");
	}

	@Test
	void createRejectsPrivateAddress() throws Exception {
		given(hostResolver.resolve("internal.example.com")).willReturn(List.of(InetAddress.getByName("10.0.0.5")));

		var result = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(7))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"http://internal.example.com/\"}");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
			.hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(result).bodyJson()
			.extractingPath("$.errors.url")
			.isEqualTo("내부망이나 로컬 주소로 연결되는 주소는 측정할 수 없습니다");
		then(auditService).shouldHaveNoInteractions();
	}

	@Test
	void createRejectsUnresolvableHost() throws Exception {
		given(hostResolver.resolve("no-such-host.example")).willThrow(new UnknownHostException());

		var result = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(7))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"url\": \"https://no-such-host.example/\"}");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.errors.url").isEqualTo("주소를 찾을 수 없습니다");
	}

	@Test
	void createRejectsMissingUrl() {
		var result = mvc.post()
			.uri("/api/v1/audits")
			.with(TestLogins.loginAs(7))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{}");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.errors.url").isEqualTo("url은 필수입니다");
	}

	@Test
	void getIsOpenWithoutLogin() {
		given(auditService.get(JOB_ID)).willReturn(new AuditDetail(
				Audit.request(JOB_ID, "https://example.com", Instant.parse("2026-12-08T09:00:00Z"), 7L), null,
				List.of()));

		var result = mvc.get().uri("/api/v1/audits/{id}", JOB_ID);

		// 공유 링크로 연 리포트에는 주인 정보가 없다
		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().doesNotHavePath("$.userId");
	}

	@Test
	void getReturnsCompletedAuditWithCategoryReports() {
		Audit audit = Audit.request(JOB_ID, "https://example.com", Instant.parse("2026-12-08T09:00:00Z"));
		audit.complete(Map.of("accessibility", 0.78), Instant.parse("2026-12-08T09:01:12Z"));
		given(auditService.get(JOB_ID)).willReturn(new AuditDetail(audit, "13.7.0",
				List.of(new CategoryReport("accessibility", "접근성", 0.78, 20,
						List.of(new Deduction("image-alt", "alt 없음", 0.0, "binary", 10, 6.1, 2, null)), List.of(),
						List.of()))));

		var result = mvc.get().uri("/api/v1/audits/{id}", JOB_ID);

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("COMPLETED");
		assertThat(result).bodyJson().extractingPath("$.scores.accessibility").isEqualTo(0.78);
		assertThat(result).bodyJson().extractingPath("$.lighthouseVersion").isEqualTo("13.7.0");
		assertThat(result).bodyJson().extractingPath("$.categories[0].title").isEqualTo("접근성");
		assertThat(result).bodyJson().extractingPath("$.categories[0].passedCount").isEqualTo(20);
		assertThat(result).bodyJson().extractingPath("$.categories[0].deductions[0].id").isEqualTo("image-alt");
		assertThat(result).bodyJson().extractingPath("$.categories[0].deductions[0].deduction").isEqualTo(6.1);
		assertThat(result).bodyJson().extractingPath("$.categories[0].deductions[0].nodeCount").isEqualTo(2);
		assertThat(result).bodyJson().extractingPath("$.measuredAt").isEqualTo("2026-12-08T09:01:12Z");
	}

	@Test
	void getPendingAuditHasEmptyCategories() {
		given(auditService.get(JOB_ID)).willReturn(new AuditDetail(
				Audit.request(JOB_ID, "https://example.com", Instant.parse("2026-12-08T09:00:00Z")), null, List.of()));

		var result = mvc.get().uri("/api/v1/audits/{id}", JOB_ID);

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().extractingPath("$.categories").asArray().isEmpty();
		assertThat(result).bodyJson().extractingPath("$.lighthouseVersion").isNull();
	}

	@Test
	void getLighthouseAuditReturnsNodesAndTables() {
		given(auditService.getLighthouseAudit(JOB_ID, "image-alt")).willReturn(new LighthouseAuditDetail("image-alt",
				"alt 없음", "설명", 0.0, "binary", null,
				List.of(new Node("body > img", "<img>", "Fix any of the following", "img")),
				List.of(new Table(List.of(new Heading("url", "주소", "url")),
						List.of(List.of(new Cell("url", "https://example.com/a.png", null))))),
				null));

		var result = mvc.get().uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", JOB_ID, "image-alt");

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().extractingPath("$.nodes[0].selector").isEqualTo("body > img");
		assertThat(result).bodyJson().extractingPath("$.nodes[0].explanation").isEqualTo("Fix any of the following");
		assertThat(result).bodyJson().extractingPath("$.tables[0].headings[0].label").isEqualTo("주소");
		assertThat(result).bodyJson().extractingPath("$.tables[0].rows[0][0].text").isEqualTo("https://example.com/a.png");
		assertThat(result).bodyJson().extractingPath("$.contributors").isNull();
	}

	@Test
	void getLighthouseAuditOfMetricReturnsContributors() {
		given(auditService.getLighthouseAudit(JOB_ID, "first-contentful-paint"))
			.willReturn(new LighthouseAuditDetail("first-contentful-paint", "FCP", "설명", 0.26, "numeric", "3.1초",
					List.of(), List.of(), new MetricContributors("FCP", true, List.of(new Contributor(
							"render-blocking-insight", "렌더링 차단 요청", 0.0, "metricSavings", 1850, "예상 절감 1,850ms")))));

		var result = mvc.get().uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", JOB_ID, "first-contentful-paint");

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().extractingPath("$.contributors.acronym").isEqualTo("FCP");
		assertThat(result).bodyJson().extractingPath("$.contributors.recorded").isEqualTo(true);
		assertThat(result).bodyJson().extractingPath("$.contributors.audits[0].id").isEqualTo("render-blocking-insight");
		assertThat(result).bodyJson().extractingPath("$.contributors.audits[0].savings").isEqualTo(1850.0);
	}

	@Test
	void getLighthouseAuditReturnsProblemDetailWhenMissing() {
		given(auditService.getLighthouseAudit(JOB_ID, "no-such-audit"))
			.willThrow(new LighthouseAuditNotFoundException(JOB_ID, "no-such-audit"));

		var result = mvc.get().uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", JOB_ID, "no-such-audit");

		assertThat(result).hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
	}

	@Test
	void getReturnsProblemDetailWhenMissing() {
		given(auditService.get(JOB_ID)).willThrow(new AuditNotFoundException(JOB_ID));

		var result = mvc.get().uri("/api/v1/audits/{id}", JOB_ID);

		assertThat(result).hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("측정을 찾을 수 없습니다: " + JOB_ID);
	}

}
