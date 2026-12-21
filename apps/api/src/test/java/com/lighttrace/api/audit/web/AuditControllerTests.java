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
import com.lighttrace.api.audit.service.KwcagResult;
import com.lighttrace.api.audit.service.KwcagResult.AuditOutcome;
import com.lighttrace.api.audit.service.KwcagResult.Guideline;
import com.lighttrace.api.audit.service.KwcagResult.Item;
import com.lighttrace.api.audit.service.KwcagResult.ItemRef;
import com.lighttrace.api.audit.service.KwcagResult.ItemStatus;
import com.lighttrace.api.audit.service.KwcagResult.Link;
import com.lighttrace.api.audit.service.KwcagResult.LinkedAudit;
import com.lighttrace.api.audit.service.KwcagResult.Principle;
import com.lighttrace.api.audit.service.KwcagResult.UnmappedAudit;
import com.lighttrace.api.audit.service.KwcagResult.UnmappedReason;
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
import com.lighttrace.api.kwcag.KwcagCatalog.Mapping;
import com.lighttrace.api.kwcag.KwcagCatalog.Relation;
import com.lighttrace.api.kwcag.KwcagCatalog.Standard;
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
				List.of(), null));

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
						List.of(new Deduction("image-alt", "이미지의 대체 텍스트(`alt`) 제공", 0.0, "binary", 10, 6.1, 2, null,
								new Link(List.of(new ItemRef("5.1.1", Relation.VIOLATION)), null))),
						List.of(), List.of())),
				null));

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
		assertThat(result).bodyJson().extractingPath("$.categories[0].deductions[0].kwcag.items[0].id").isEqualTo("5.1.1");
		assertThat(result).bodyJson()
			.extractingPath("$.categories[0].deductions[0].kwcag.items[0].relation")
			.isEqualTo("VIOLATION");
		assertThat(result).bodyJson().extractingPath("$.categories[0].deductions[0].kwcag.unmappedReason").isNull();
		assertThat(result).bodyJson().extractingPath("$.kwcag").isNull();
		assertThat(result).bodyJson().extractingPath("$.measuredAt").isEqualTo("2026-12-08T09:01:12Z");
	}

	@Test
	void getReturnsKwcagItemsWithEveryField() {
		Audit audit = Audit.request(JOB_ID, "https://example.com", Instant.parse("2026-12-08T09:00:00Z"));
		audit.complete(Map.of("accessibility", 0.78), Instant.parse("2026-12-08T09:01:12Z"));
		// 숫자 필드마다 다른 값을 넣어 자리가 바뀌면 드러나게 한다
		KwcagResult kwcag = new KwcagResult(
				new Standard("KS X OT0003:2022", "한국형 웹 콘텐츠 접근성 지침 2.2", "2.2", "2022-12-28"),
				new Mapping("2026-12-13", "2.2", "13.7.0", "4.14.1"), false,
				List.of(new Principle("5", "인식의 용이성",
						List.of(new Guideline("5.1", "대체 텍스트",
								List.of(new Item("5.1.1", "적절한 대체 텍스트 제공", "요구 문장", "자동 검사 범위", ItemStatus.VIOLATION,
										List.of(new LinkedAudit("image-alt", "이미지의 대체 텍스트(`alt`) 제공", Relation.VIOLATION,
												"WCAG 1.1.1", AuditOutcome.FAILED, 0.25, 3, 4.5)))))))),
				List.of(new UnmappedAudit("meta-viewport", "화면 확대 막지 않기", UnmappedReason.NO_KWCAG_ITEM, "WCAG 1.4.4",
						AuditOutcome.FAILED, 0.5, 7, 1.25)));
		given(auditService.get(JOB_ID)).willReturn(new AuditDetail(audit, "12.8.2", List.of(), kwcag));

		var result = mvc.get().uri("/api/v1/audits/{id}", JOB_ID);

		assertThat(result).hasStatusOk();
		var json = assertThat(result).bodyJson();
		json.extractingPath("$.kwcag.standard.id").isEqualTo("KS X OT0003:2022");
		json.extractingPath("$.kwcag.standard.version").isEqualTo("2.2");
		json.extractingPath("$.kwcag.standard.revisedAt").isEqualTo("2022-12-28");
		json.extractingPath("$.kwcag.mapping.revision").isEqualTo("2026-12-13");
		json.extractingPath("$.kwcag.mapping.lighthouse").isEqualTo("13.7.0");
		json.extractingPath("$.kwcag.mapping.axeCore").isEqualTo("4.14.1");
		json.extractingPath("$.kwcag.lighthouseMajorMatches").isEqualTo(false);
		json.extractingPath("$.kwcag.principles[0].name").isEqualTo("인식의 용이성");
		json.extractingPath("$.kwcag.principles[0].guidelines[0].id").isEqualTo("5.1");
		String item = "$.kwcag.principles[0].guidelines[0].items[0]";
		json.extractingPath(item + ".id").isEqualTo("5.1.1");
		json.extractingPath(item + ".name").isEqualTo("적절한 대체 텍스트 제공");
		json.extractingPath(item + ".requirement").isEqualTo("요구 문장");
		json.extractingPath(item + ".automatedScope").isEqualTo("자동 검사 범위");
		json.extractingPath(item + ".status").isEqualTo("VIOLATION");
		json.extractingPath(item + ".audits[0].id").isEqualTo("image-alt");
		json.extractingPath(item + ".audits[0].title").isEqualTo("이미지의 대체 텍스트(`alt`) 제공");
		json.extractingPath(item + ".audits[0].relation").isEqualTo("VIOLATION");
		json.extractingPath(item + ".audits[0].basis").isEqualTo("WCAG 1.1.1");
		json.extractingPath(item + ".audits[0].outcome").isEqualTo("FAILED");
		json.extractingPath(item + ".audits[0].score").isEqualTo(0.25);
		json.extractingPath(item + ".audits[0].nodeCount").isEqualTo(3);
		json.extractingPath(item + ".audits[0].deduction").isEqualTo(4.5);
		json.extractingPath("$.kwcag.unmappedAudits[0].id").isEqualTo("meta-viewport");
		json.extractingPath("$.kwcag.unmappedAudits[0].title").isEqualTo("화면 확대 막지 않기");
		json.extractingPath("$.kwcag.unmappedAudits[0].reason").isEqualTo("NO_KWCAG_ITEM");
		json.extractingPath("$.kwcag.unmappedAudits[0].note").isEqualTo("WCAG 1.4.4");
		json.extractingPath("$.kwcag.unmappedAudits[0].outcome").isEqualTo("FAILED");
		json.extractingPath("$.kwcag.unmappedAudits[0].score").isEqualTo(0.5);
		json.extractingPath("$.kwcag.unmappedAudits[0].nodeCount").isEqualTo(7);
		json.extractingPath("$.kwcag.unmappedAudits[0].deduction").isEqualTo(1.25);
	}

	@Test
	void getPendingAuditHasEmptyCategories() {
		given(auditService.get(JOB_ID)).willReturn(new AuditDetail(
				Audit.request(JOB_ID, "https://example.com", Instant.parse("2026-12-08T09:00:00Z")), null, List.of(),
				null));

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
				null, new Link(List.of(), UnmappedReason.NOT_IN_MAPPING)));

		var result = mvc.get().uri("/api/v1/audits/{id}/lighthouse-audits/{auditId}", JOB_ID, "image-alt");

		assertThat(result).hasStatusOk();
		assertThat(result).bodyJson().extractingPath("$.nodes[0].selector").isEqualTo("body > img");
		assertThat(result).bodyJson().extractingPath("$.nodes[0].explanation").isEqualTo("Fix any of the following");
		assertThat(result).bodyJson().extractingPath("$.tables[0].headings[0].label").isEqualTo("주소");
		assertThat(result).bodyJson().extractingPath("$.tables[0].rows[0][0].text").isEqualTo("https://example.com/a.png");
		assertThat(result).bodyJson().extractingPath("$.contributors").isNull();
		assertThat(result).bodyJson().extractingPath("$.kwcag.items").asArray().isEmpty();
		assertThat(result).bodyJson().extractingPath("$.kwcag.unmappedReason").isEqualTo("NOT_IN_MAPPING");
	}

	@Test
	void getLighthouseAuditOfMetricReturnsContributors() {
		given(auditService.getLighthouseAudit(JOB_ID, "first-contentful-paint"))
			.willReturn(new LighthouseAuditDetail("first-contentful-paint", "FCP", "설명", 0.26, "numeric", "3.1초",
					List.of(), List.of(), new MetricContributors("FCP", true, List.of(new Contributor(
							"render-blocking-insight", "렌더링 차단 요청", 0.0, "metricSavings", 1850, "예상 절감 1,850ms"))),
					null));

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
