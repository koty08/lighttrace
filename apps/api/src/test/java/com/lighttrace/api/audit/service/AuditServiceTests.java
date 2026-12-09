package com.lighttrace.api.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.domain.AuditLhr;
import com.lighttrace.api.audit.domain.AuditStatus;
import com.lighttrace.api.audit.repository.AuditLhrRepository;
import com.lighttrace.api.audit.repository.AuditRepository;
import com.lighttrace.api.audit.service.AuditDetail.FailedAudit;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.json.JsonMapper;

class AuditServiceTests {

	private static final String JOB_ID = "01JF3K8Z5Q9X7V2M4N6P8R0T1W";

	private static final Instant REQUESTED_AT = Instant.parse("2026-12-08T09:00:00Z");

	private static final Instant MEASURED_AT = Instant.parse("2026-12-08T09:01:12Z");

	private final AuditRepository auditRepository = mock();

	private final AuditLhrRepository auditLhrRepository = mock();

	private final ApplicationEventPublisher events = mock();

	private final AuditService service = new AuditService(auditRepository, auditLhrRepository, events,
			JsonMapper.builder().build());

	private Audit pendingAudit() {
		Audit audit = Audit.request(JOB_ID, "https://example.com", REQUESTED_AT);
		given(auditRepository.findByIdForUpdate(JOB_ID)).willReturn(Optional.of(audit));
		return audit;
	}

	@Test
	void requestSavesPendingAuditAndPublishesEvent() {
		given(auditRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));

		Audit audit = service.request("https://example.com");

		assertThat(audit.getStatus()).isEqualTo(AuditStatus.PENDING);
		assertThat(audit.getId()).matches("[0-9A-HJKMNP-TV-Z]{26}");
		ArgumentCaptor<AuditRequestedEvent> event = ArgumentCaptor.forClass(AuditRequestedEvent.class);
		then(events).should().publishEvent(event.capture());
		assertThat(event.getValue()).isEqualTo(new AuditRequestedEvent(audit.getId(), "https://example.com",
				List.of("performance", "accessibility"), audit.getRequestedAt()));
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
	void failedAuditsListsOnlyFailingScoredAuditsByWeight() {
		String lhr = """
				{
				  "categories": {
				    "accessibility": {
				      "auditRefs": [
				        { "id": "html-has-lang", "weight": 7 },
				        { "id": "image-alt", "weight": 10 },
				        { "id": "color-contrast", "weight": 7 },
				        { "id": "button-name", "weight": 10 },
				        { "id": "tabindex", "weight": 0 },
				        { "id": "missing", "weight": 3 }
				      ]
				    }
				  },
				  "audits": {
				    "html-has-lang": { "title": "lang", "score": 0, "scoreDisplayMode": "binary" },
				    "image-alt": { "title": "alt", "score": 0, "scoreDisplayMode": "binary",
				      "details": { "items": [{}, {}] } },
				    "color-contrast": { "title": "contrast", "score": 1, "scoreDisplayMode": "binary" },
				    "button-name": { "title": "button", "score": null, "scoreDisplayMode": "notApplicable" },
				    "tabindex": { "title": "tabindex", "score": null, "scoreDisplayMode": "manual" }
				  }
				}
				""";

		assertThat(service.failedAudits(lhr)).containsExactly(new FailedAudit("image-alt", "alt", 0.0, "binary", 2),
				new FailedAudit("html-has-lang", "lang", 0.0, "binary", 0));
	}

}
