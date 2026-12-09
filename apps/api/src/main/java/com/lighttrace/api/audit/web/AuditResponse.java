package com.lighttrace.api.audit.web;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.domain.AuditStatus;
import com.lighttrace.api.audit.service.AuditDetail;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Schema(description = "측정 1건")
public record AuditResponse(
		@Schema(description = "측정 ID (ULID)", example = "01JF3K8Z5Q9X7V2M4N6P8R0T1W") String id,
		@Schema(description = "측정한 페이지 주소") String url,
		@Schema(description = "PENDING: 측정 중, COMPLETED: 완료, FAILED: 측정 불가") AuditStatus status,
		Instant requestedAt,
		@Schema(description = "측정이 끝난 시각. PENDING이면 null") Instant measuredAt,
		@Schema(description = "카테고리별 점수 (0~1). COMPLETED가 아니면 null",
				example = "{\"performance\": 0.82, \"accessibility\": 0.91}") Map<String, Double> scores,
		@Schema(description = "통과하지 못한 Lighthouse audit (가중치 큰 순)") List<FailedAuditResponse> audits,
		@Schema(description = "FAILED일 때 실패 원인") ErrorResponse error) {

	public record FailedAuditResponse(@Schema(example = "image-alt") String id, String title, Double score,
			@Schema(example = "binary") String scoreDisplayMode,
			@Schema(description = "위반한 요소 수") int nodeCount) {
	}

	public record ErrorResponse(@Schema(example = "BLOCKED_URL") String code, String message) {
	}

	static AuditResponse from(Audit audit) {
		return from(new AuditDetail(audit, List.of()));
	}

	static AuditResponse from(AuditDetail detail) {
		Audit audit = detail.audit();
		boolean completed = audit.getStatus() == AuditStatus.COMPLETED;
		List<FailedAuditResponse> audits = detail.failedAudits()
			.stream()
			.map(a -> new FailedAuditResponse(a.id(), a.title(), a.score(), a.scoreDisplayMode(), a.nodeCount()))
			.toList();
		ErrorResponse error = audit.getStatus() == AuditStatus.FAILED
				? new ErrorResponse(audit.getErrorCode(), audit.getErrorMessage()) : null;
		return new AuditResponse(audit.getId(), audit.getUrl(), audit.getStatus(), audit.getRequestedAt(),
				audit.getMeasuredAt(), completed ? audit.scores() : null, audits, error);
	}

}
