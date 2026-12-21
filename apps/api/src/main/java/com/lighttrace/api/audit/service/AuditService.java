package com.lighttrace.api.audit.service;

import com.github.f4b6a3.ulid.UlidCreator;
import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.domain.AuditLhr;
import com.lighttrace.api.audit.repository.AuditLhrRepository;
import com.lighttrace.api.audit.repository.AuditRepository;
import com.lighttrace.api.audit.service.AuditDetail.CategoryReport;
import com.lighttrace.api.kwcag.KwcagCatalog;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AuditService {

	private static final Logger log = LoggerFactory.getLogger(AuditService.class);

	/** 측정 카테고리. performance가 있으면 worker가 여러 번 재서 성능 점수가 가운데인 실행을 돌려준다 */
	static final List<String> CATEGORIES = List.of(Audit.PERFORMANCE, Audit.ACCESSIBILITY);

	/** audit.request 발행 실패 (브로커 연결 실패, 확인 거부·시간 초과) */
	public static final String PUBLISH_FAILED = "PUBLISH_FAILED";

	/** 최근 측정 기록으로 돌려주는 최대 건수 */
	static final int HISTORY_LIMIT = 20;

	private final AuditRepository auditRepository;

	private final AuditLhrRepository auditLhrRepository;

	private final ApplicationEventPublisher events;

	private final JsonMapper jsonMapper;

	private final KwcagCatalog kwcagCatalog;

	public AuditService(AuditRepository auditRepository, AuditLhrRepository auditLhrRepository,
			ApplicationEventPublisher events, JsonMapper jsonMapper, KwcagCatalog kwcagCatalog) {
		this.auditRepository = auditRepository;
		this.auditLhrRepository = auditLhrRepository;
		this.events = events;
		this.jsonMapper = jsonMapper;
		this.kwcagCatalog = kwcagCatalog;
	}

	/**
	 * 측정 요청을 저장한다. audit.request 발행은 커밋 후에 일어난다 ({@link AuditRequestedEvent}).
	 *
	 * @param userId 요청한 사용자
	 */
	@Transactional
	public Audit request(String url, long userId) {
		String id = UlidCreator.getMonotonicUlid().toString();
		// PostgreSQL timestamptz는 마이크로초까지 저장하므로 응답과 저장 값이 같도록 맞춘다
		Instant requestedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
		Audit audit = auditRepository.save(Audit.request(id, url, requestedAt, userId));
		events.publishEvent(new AuditRequestedEvent(id, url, CATEGORIES, requestedAt));
		return audit;
	}

	@Transactional(readOnly = true)
	public AuditDetail get(String id) {
		Audit audit = auditRepository.findById(id).orElseThrow(() -> new AuditNotFoundException(id));
		return auditLhrRepository.findById(id).map(stored -> {
			JsonNode lhr = jsonMapper.readTree(stored.getLhr());
			List<CategoryReport> categories = LhrReport.categories(lhr, kwcagCatalog);
			CategoryReport accessibility = categories.stream()
				.filter(c -> Audit.ACCESSIBILITY.equals(c.id()))
				.findFirst()
				.orElse(null);
			return new AuditDetail(audit, LhrReport.lighthouseVersion(lhr), categories,
					KwcagReport.of(lhr, kwcagCatalog, accessibility));
		}).orElseGet(() -> new AuditDetail(audit, null, List.of(), null));
	}

	/** 사용자가 요청한 최근 측정. 기록에서 뺀 측정은 빠진다 */
	@Transactional(readOnly = true)
	public List<Audit> history(long userId) {
		return auditRepository.findHistory(userId, Limit.of(HISTORY_LIMIT));
	}

	/** 사용자의 기록에서만 뺀다. 측정은 남아 리포트 링크가 계속 열린다. 남의 측정이면 없는 측정과 같은 오류다 */
	@Transactional
	public void removeFromHistory(String id, long userId) {
		if (auditRepository.removeFromHistory(id, userId, Instant.now()) == 0) {
			throw new AuditNotFoundException(id);
		}
	}

	/**
	 * 측정 결과에 담긴 Lighthouse audit 하나의 상세 (위반 요소, details 표, 성능 지표면 영향을 준 audit, 접근성 audit이면 이어진 KWCAG
	 * 검사항목)
	 */
	@Transactional(readOnly = true)
	public LighthouseAuditDetail getLighthouseAudit(String id, String lighthouseAuditId) {
		if (!auditRepository.existsById(id)) {
			throw new AuditNotFoundException(id);
		}
		JsonNode found = jsonMapper.readTree(auditLhrRepository.findLighthouseAudit(id, lighthouseAuditId)
			.orElseThrow(() -> new LighthouseAuditNotFoundException(id, lighthouseAuditId)));
		return LhrReport.lighthouseAudit(found.path("audit"), found.path("metricContext"),
				found.path("accessibility").asBoolean(false) ? kwcagCatalog : null);
	}

	/**
	 * worker가 돌려준 결과를 반영한다. 같은 결과가 두 번 올 수 있으므로 jobId 기준으로 멱등 처리한다: 이미 결과가 반영된
	 * 측정이면 무시한다.
	 */
	@Transactional
	public void applyResult(AuditResult result) {
		Audit audit = auditRepository.findByIdForUpdate(result.jobId()).orElse(null);
		if (audit == null) {
			log.warn("알 수 없는 jobId의 결과를 무시합니다: {}", result.jobId());
			return;
		}
		if (!audit.isPending()) {
			log.info("이미 결과가 반영된 측정이라 중복 결과를 무시합니다: {} ({})", audit.getId(), audit.getStatus());
			return;
		}
		switch (result) {
			case AuditResult.Succeeded s -> {
				audit.complete(s.scores(), s.measuredAt());
				if (s.lhrJson() != null) {
					auditLhrRepository.save(new AuditLhr(audit.getId(), s.lhrJson()));
				}
			}
			case AuditResult.Failed f -> audit.fail(f.errorCode(), f.errorMessage(), f.measuredAt());
		}
	}

	/**
	 * audit.request 발행에 실패한 측정을 FAILED로 바꾼다. 요청 트랜잭션이 커밋된 뒤(AFTER_COMMIT)에 불리므로 새 트랜잭션에서
	 * 실행해야 한다. 기존 트랜잭션에 합류하면 이미 끝난 트랜잭션이라 변경이 커밋되지 않는다.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void failPublish(String jobId) {
		applyResult(new AuditResult.Failed(jobId, PUBLISH_FAILED, "측정 작업을 보내지 못했습니다. 다시 요청해 주세요",
				Instant.now()));
	}

}
