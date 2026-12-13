package com.lighttrace.api.audit.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.service.AuditNotFoundException;
import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.security.TestLogins;
import com.lighttrace.api.common.security.WebSecuritySlice;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(AuditHistoryController.class)
@WebSecuritySlice
class AuditHistoryControllerTests {

	private static final String JOB_ID = "01JF3K8Z5Q9X7V2M4N6P8R0T1W";

	private static final Instant REQUESTED_AT = Instant.parse("2026-12-08T09:00:00Z");

	private static final Instant MEASURED_AT = Instant.parse("2026-12-08T09:01:12Z");

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private AuditService auditService;

	@Test
	void listReturnsScoresAndFailureReason() {
		Audit completed = Audit.request(JOB_ID, "https://example.com", REQUESTED_AT, 7L);
		// 성능 점수를 내지 못한 측정
		Map<String, Double> scores = new HashMap<>();
		scores.put("accessibility", 0.91);
		scores.put("performance", null);
		completed.complete(scores, MEASURED_AT);
		Audit failed = Audit.request("01JF3K8Z5Q9X7V2M4N6P8R0T2X", "https://example.org", REQUESTED_AT, 7L);
		failed.fail("DNS_FAILURE", "호스트를 찾을 수 없습니다", MEASURED_AT);
		given(auditService.history(7L)).willReturn(List.of(completed, failed));

		var result = mvc.get().uri("/api/v1/me/audits").with(TestLogins.loginAs(7));

		assertThat(result).hasStatusOk().bodyJson().isStrictlyEqualTo("""
				[
				  {
				    "id": "01JF3K8Z5Q9X7V2M4N6P8R0T1W",
				    "url": "https://example.com",
				    "status": "COMPLETED",
				    "requestedAt": "2026-12-08T09:00:00Z",
				    "accessibilityScore": 0.91,
				    "performanceScore": null,
				    "errorCode": null
				  },
				  {
				    "id": "01JF3K8Z5Q9X7V2M4N6P8R0T2X",
				    "url": "https://example.org",
				    "status": "FAILED",
				    "requestedAt": "2026-12-08T09:00:00Z",
				    "accessibilityScore": null,
				    "performanceScore": null,
				    "errorCode": "DNS_FAILURE"
				  }
				]
				""");
	}

	@Test
	void listWithoutLoginIsUnauthorized() {
		assertThat(mvc.get().uri("/api/v1/me/audits")).hasStatus(HttpStatus.UNAUTHORIZED)
			.hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
		then(auditService).shouldHaveNoInteractions();
	}

	@Test
	void removeTakesAuditOutOfMyHistory() {
		var result = mvc.delete().uri("/api/v1/me/audits/{id}", JOB_ID).with(TestLogins.loginAs(7)).with(csrf());

		assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
		then(auditService).should().removeFromHistory(JOB_ID, 7L);
	}

	@Test
	void removeReturnsNotFoundForAuditThatIsNotMine() {
		willThrow(new AuditNotFoundException(JOB_ID)).given(auditService).removeFromHistory(JOB_ID, 7L);

		var result = mvc.delete().uri("/api/v1/me/audits/{id}", JOB_ID).with(TestLogins.loginAs(7)).with(csrf());

		assertThat(result).hasStatus(HttpStatus.NOT_FOUND).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
	}

	@Test
	void removeWithoutLoginIsUnauthorized() {
		var result = mvc.delete().uri("/api/v1/me/audits/{id}", JOB_ID).with(csrf());

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		then(auditService).shouldHaveNoInteractions();
	}

}
