package com.lighttrace.api.audit.service;

import com.github.f4b6a3.ulid.UlidCreator;
import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.domain.AuditLhr;
import com.lighttrace.api.audit.repository.AuditLhrRepository;
import com.lighttrace.api.audit.repository.AuditRepository;
import com.lighttrace.api.audit.service.AuditDetail.FailedAudit;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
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

	/** 점수가 0~1로 나오는 audit. informative·manual·notApplicable은 통과/실패가 없다 */
	private static final Set<String> SCORED_DISPLAY_MODES = Set.of("binary", "numeric", "metricSavings");

	private final AuditRepository auditRepository;

	private final AuditLhrRepository auditLhrRepository;

	private final ApplicationEventPublisher events;

	private final JsonMapper jsonMapper;

	public AuditService(AuditRepository auditRepository, AuditLhrRepository auditLhrRepository,
			ApplicationEventPublisher events, JsonMapper jsonMapper) {
		this.auditRepository = auditRepository;
		this.auditLhrRepository = auditLhrRepository;
		this.events = events;
		this.jsonMapper = jsonMapper;
	}

	/** 측정 요청을 저장한다. audit.request 발행은 커밋 후에 일어난다 ({@link AuditRequestedEvent}) */
	@Transactional
	public Audit request(String url) {
		String id = UlidCreator.getMonotonicUlid().toString();
		// PostgreSQL timestamptz는 마이크로초까지 저장하므로 응답과 저장 값이 같도록 맞춘다
		Instant requestedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
		Audit audit = auditRepository.save(Audit.request(id, url, requestedAt));
		events.publishEvent(new AuditRequestedEvent(id, url, CATEGORIES, requestedAt));
		return audit;
	}

	@Transactional(readOnly = true)
	public AuditDetail get(String id) {
		Audit audit = auditRepository.findById(id).orElseThrow(() -> new AuditNotFoundException(id));
		List<FailedAudit> failedAudits = auditLhrRepository.findById(id)
			.map(lhr -> failedAudits(lhr.getLhr()))
			.orElse(List.of());
		return new AuditDetail(audit, failedAudits);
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

	/** LHR에서 통과하지 못한 audit을 카테고리 내 가중치가 큰 순서로 뽑는다 */
	List<FailedAudit> failedAudits(String lhrJson) {
		JsonNode lhr = jsonMapper.readTree(lhrJson);

		Map<String, Double> weights = new LinkedHashMap<>();
		for (JsonNode category : lhr.path("categories")) {
			for (JsonNode ref : category.path("auditRefs")) {
				weights.merge(ref.path("id").asString(), ref.path("weight").asDouble(0), Math::max);
			}
		}

		List<FailedAudit> failed = new ArrayList<>();
		weights.forEach((id, weight) -> {
			JsonNode audit = lhr.path("audits").path(id);
			JsonNode score = audit.path("score");
			String mode = audit.path("scoreDisplayMode").asString("");
			if (score.isNumber() && score.asDouble() < 1 && SCORED_DISPLAY_MODES.contains(mode)) {
				failed.add(new FailedAudit(id, audit.path("title").asString(""), score.asDouble(), mode,
						audit.path("details").path("items").size()));
			}
		});
		failed.sort(Comparator.comparingDouble((FailedAudit a) -> weights.get(a.id())).reversed());
		return failed;
	}

}
