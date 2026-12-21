package com.lighttrace.api.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.domain.AuditLhr;
import com.lighttrace.api.audit.domain.AuditStatus;
import com.lighttrace.api.audit.repository.AuditLhrRepository;
import com.lighttrace.api.audit.repository.AuditRepository;
import com.lighttrace.api.kwcag.KwcagCatalog;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import tools.jackson.databind.json.JsonMapper;

class AuditServiceTests {

	private static final String JOB_ID = "01JF3K8Z5Q9X7V2M4N6P8R0T1W";

	private static final Instant REQUESTED_AT = Instant.parse("2026-12-08T09:00:00Z");

	private static final Instant MEASURED_AT = Instant.parse("2026-12-08T09:01:12Z");

	private final AuditRepository auditRepository = mock();

	private final AuditLhrRepository auditLhrRepository = mock();

	private final ApplicationEventPublisher events = mock();

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final AuditService service = new AuditService(auditRepository, auditLhrRepository, events, JSON,
			KwcagCatalog.load(JSON));

	private Audit pendingAudit() {
		Audit audit = Audit.request(JOB_ID, "https://example.com", REQUESTED_AT);
		given(auditRepository.findByIdForUpdate(JOB_ID)).willReturn(Optional.of(audit));
		return audit;
	}

	@Test
	void requestSavesPendingAuditAndPublishesEvent() {
		given(auditRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));

		Audit audit = service.request("https://example.com", 7L);

		assertThat(audit.getStatus()).isEqualTo(AuditStatus.PENDING);
		assertThat(audit.getUserId()).isEqualTo(7L);
		assertThat(audit.getId()).matches("[0-9A-HJKMNP-TV-Z]{26}");
		ArgumentCaptor<AuditRequestedEvent> event = ArgumentCaptor.forClass(AuditRequestedEvent.class);
		then(events).should().publishEvent(event.capture());
		assertThat(event.getValue()).isEqualTo(new AuditRequestedEvent(audit.getId(), "https://example.com",
				List.of("performance", "accessibility"), audit.getRequestedAt()));
	}

	@Test
	void historyIsLimitedToRecentAudits() {
		Audit audit = Audit.request(JOB_ID, "https://example.com", REQUESTED_AT, 7L);
		given(auditRepository.findHistory(7L, Limit.of(20))).willReturn(List.of(audit));

		assertThat(service.history(7L)).containsExactly(audit);
	}

	@Test
	void removingFromHistoryFailsWhenAuditIsNotMine() {
		given(auditRepository.removeFromHistory(eq(JOB_ID), eq(7L), any())).willReturn(1);

		service.removeFromHistory(JOB_ID, 7L);

		assertThatThrownBy(() -> service.removeFromHistory(JOB_ID, 8L)).isInstanceOf(AuditNotFoundException.class);
	}

	@Test
	void succeededResultCompletesAuditAndStoresLhr() {
		Audit audit = pendingAudit();

		service.applyResult(new AuditResult.Succeeded(JOB_ID, Map.of("accessibility", 0.78), "{\"audits\":{}}",
				MEASURED_AT));

		assertThat(audit.getStatus()).isEqualTo(AuditStatus.COMPLETED);
		assertThat(audit.scores()).containsExactly(Map.entry("accessibility", 0.78));
		assertThat(audit.getMeasuredAt()).isEqualTo(MEASURED_AT);
		ArgumentCaptor<AuditLhr> lhr = ArgumentCaptor.forClass(AuditLhr.class);
		then(auditLhrRepository).should().save(lhr.capture());
		assertThat(lhr.getValue().getId()).isEqualTo(JOB_ID);
		assertThat(lhr.getValue().getLhr()).isEqualTo("{\"audits\":{}}");
	}

	@Test
	void succeededResultWithoutLhrKeepsNullScores() {
		Audit audit = pendingAudit();
		Map<String, Double> scores = new HashMap<>();
		scores.put("accessibility", null);

		service.applyResult(new AuditResult.Succeeded(JOB_ID, scores, null, MEASURED_AT));

		assertThat(audit.getStatus()).isEqualTo(AuditStatus.COMPLETED);
		assertThat(audit.scores()).isEmpty();
		then(auditLhrRepository).should(never()).save(any());
	}

	@Test
	void failedResultFailsAudit() {
		Audit audit = pendingAudit();

		service.applyResult(new AuditResult.Failed(JOB_ID, "BLOCKED_URL", "차단된 주소", MEASURED_AT));

		assertThat(audit.getStatus()).isEqualTo(AuditStatus.FAILED);
		assertThat(audit.getErrorCode()).isEqualTo("BLOCKED_URL");
		assertThat(audit.getErrorMessage()).isEqualTo("차단된 주소");
	}

	@Test
	void failPublishFailsPendingAudit() {
		Audit audit = pendingAudit();

		service.failPublish(JOB_ID);

		assertThat(audit.getStatus()).isEqualTo(AuditStatus.FAILED);
		assertThat(audit.getErrorCode()).isEqualTo(AuditService.PUBLISH_FAILED);
		assertThat(audit.getMeasuredAt()).isNotNull();
	}

	@Test
	void duplicateResultIsIgnored() {
		Audit audit = pendingAudit();
		service.applyResult(new AuditResult.Succeeded(JOB_ID, Map.of("accessibility", 0.78), null, MEASURED_AT));

		service.applyResult(new AuditResult.Succeeded(JOB_ID, Map.of("accessibility", 0.5), "{}", MEASURED_AT));
		service.applyResult(new AuditResult.Failed(JOB_ID, "BLOCKED_URL", "차단된 주소", MEASURED_AT));

		assertThat(audit.getStatus()).isEqualTo(AuditStatus.COMPLETED);
		assertThat(audit.scores()).containsExactly(Map.entry("accessibility", 0.78));
		then(auditLhrRepository).should(never()).save(any());
	}

	@Test
	void resultForUnknownJobIsIgnored() {
		given(auditRepository.findByIdForUpdate(JOB_ID)).willReturn(Optional.empty());

		service.applyResult(new AuditResult.Succeeded(JOB_ID, Map.of("accessibility", 0.78), "{}", MEASURED_AT));

		then(auditLhrRepository).should(never()).save(any());
	}

	@Test
	void getReadsReportFromLhr() {
		Audit audit = Audit.request(JOB_ID, "https://example.com", REQUESTED_AT);
		audit.complete(Map.of("accessibility", 0.0), MEASURED_AT);
		given(auditRepository.findById(JOB_ID)).willReturn(Optional.of(audit));
		given(auditLhrRepository.findById(JOB_ID)).willReturn(Optional.of(new AuditLhr(JOB_ID, """
				{ "lighthouseVersion": "13.7.0",
				  "categories": { "accessibility": { "id": "accessibility", "score": 0,
				    "auditRefs": [{ "id": "image-alt", "weight": 10 }] } },
				  "audits": { "image-alt": { "title": "alt 없음", "score": 0, "scoreDisplayMode": "binary" } } }
				""")));

		AuditDetail detail = service.get(JOB_ID);

		assertThat(detail.audit()).isSameAs(audit);
		assertThat(detail.lighthouseVersion()).isEqualTo("13.7.0");
		assertThat(detail.categories()).singleElement()
			.satisfies(c -> assertThat(c.deductions()).singleElement()
				.satisfies(d -> {
					assertThat(d.deduction()).isEqualTo(100.0);
					assertThat(d.title()).isEqualTo("이미지의 대체 텍스트(`alt`) 제공");
				}));
		// 접근성 결과를 KWCAG 검사항목 기준으로도 계산한다
		assertThat(detail.kwcag()).isNotNull();
		assertThat(detail.kwcag().principles().getFirst().guidelines().getFirst().items().getFirst())
			.satisfies(item -> {
				assertThat(item.id()).isEqualTo("5.1.1");
				assertThat(item.status()).isEqualTo(KwcagResult.ItemStatus.VIOLATION);
				assertThat(item.audits()).singleElement().satisfies(a -> assertThat(a.deduction()).isEqualTo(100.0));
			});
	}

	@Test
	void getWithoutLhrHasNoReport() {
		Audit audit = Audit.request(JOB_ID, "https://example.com", REQUESTED_AT);
		given(auditRepository.findById(JOB_ID)).willReturn(Optional.of(audit));
		given(auditLhrRepository.findById(JOB_ID)).willReturn(Optional.empty());

		AuditDetail detail = service.get(JOB_ID);

		assertThat(detail.lighthouseVersion()).isNull();
		assertThat(detail.categories()).isEmpty();
		assertThat(detail.kwcag()).isNull();
	}

	@Test
	void getLighthouseAuditReadsSingleAudit() {
		given(auditRepository.existsById(JOB_ID)).willReturn(true);
		given(auditLhrRepository.findLighthouseAudit(JOB_ID, "image-alt")).willReturn(Optional.of("""
				{ "audit": { "id": "image-alt", "title": "alt 없음", "details": { "type": "table",
				    "headings": [{ "key": "node", "valueType": "node" }],
				    "items": [{ "node": { "type": "node", "selector": "img" } }] } },
				  "accessibility": true, "metricContext": null }
				"""));

		LighthouseAuditDetail detail = service.getLighthouseAudit(JOB_ID, "image-alt");

		assertThat(detail.nodes()).extracting(LighthouseAuditDetail.Node::selector).containsExactly("img");
		assertThat(detail.contributors()).isNull();
		// 접근성 audit이면 직접 쓴 제목과 이어진 검사항목
		assertThat(detail.title()).isEqualTo("이미지의 대체 텍스트(`alt`) 제공");
		assertThat(detail.kwcag().items()).extracting(KwcagResult.ItemRef::id).containsExactly("5.1.1");
	}

	@Test
	void getLighthouseAuditOfMetricReadsContributorsFromContext() {
		given(auditRepository.existsById(JOB_ID)).willReturn(true);
		given(auditLhrRepository.findLighthouseAudit(JOB_ID, "first-contentful-paint")).willReturn(Optional.of("""
				{ "audit": { "id": "first-contentful-paint", "score": 0.26, "scoreDisplayMode": "numeric" },
				  "metricContext": {
				    "auditRefs": [{ "id": "first-contentful-paint", "group": "metrics", "acronym": "FCP" },
				                  { "id": "render-blocking-insight", "group": "insights" }],
				    "audits": { "render-blocking-insight": { "score": 0, "scoreDisplayMode": "metricSavings",
				      "metricSavings": { "FCP": 1850 } } } } }
				"""));

		LighthouseAuditDetail detail = service.getLighthouseAudit(JOB_ID, "first-contentful-paint");

		assertThat(detail.contributors().acronym()).isEqualTo("FCP");
		assertThat(detail.kwcag()).isNull();
		assertThat(detail.contributors().audits()).extracting(LighthouseAuditDetail.Contributor::id)
			.containsExactly("render-blocking-insight");
	}

	@Test
	void getLighthouseAuditOfUnknownAuditThrows() {
		given(auditRepository.existsById(JOB_ID)).willReturn(false);

		assertThatThrownBy(() -> service.getLighthouseAudit(JOB_ID, "image-alt"))
			.isInstanceOf(AuditNotFoundException.class);
		then(auditLhrRepository).should(never()).findLighthouseAudit(any(), any());
	}

	@Test
	void getLighthouseAuditMissingFromResultThrows() {
		given(auditRepository.existsById(JOB_ID)).willReturn(true);
		given(auditLhrRepository.findLighthouseAudit(JOB_ID, "no-such-audit")).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.getLighthouseAudit(JOB_ID, "no-such-audit"))
			.isInstanceOf(LighthouseAuditNotFoundException.class)
			.hasMessage("측정 결과에 없는 항목입니다: no-such-audit (측정 " + JOB_ID + ")");
	}

}
