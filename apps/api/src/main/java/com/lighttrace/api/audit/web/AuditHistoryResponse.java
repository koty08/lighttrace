package com.lighttrace.api.audit.web;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.domain.AuditStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;
import org.jspecify.annotations.Nullable;

@Schema(description = "내 측정 기록 한 줄. 리포트 내용은 측정 조회로 따로 받는다")
public record AuditHistoryResponse(
		@Schema(description = "측정 ID (ULID)", example = "01JF3K8Z5Q9X7V2M4N6P8R0T1W") String id,
		@Schema(description = "측정한 페이지 주소") String url,
		@Schema(description = "PENDING: 측정 중, COMPLETED: 완료, FAILED: 측정 불가") AuditStatus status,
		Instant requestedAt,
		@Schema(description = "접근성 점수 (0~1). COMPLETED가 아니거나 점수를 내지 못했으면 null",
				example = "0.91") @Nullable Double accessibilityScore,
		@Schema(description = "성능 점수 (0~1). COMPLETED가 아니거나 점수를 내지 못했으면 null",
				example = "0.82") @Nullable Double performanceScore,
		@Schema(description = "FAILED일 때 실패 원인 코드", example = "BLOCKED_URL") @Nullable String errorCode) {

	static AuditHistoryResponse from(Audit audit) {
		Map<String, Double> scores = audit.scores();
		return new AuditHistoryResponse(audit.getId(), audit.getUrl(), audit.getStatus(), audit.getRequestedAt(),
				scores.get(Audit.ACCESSIBILITY), scores.get(Audit.PERFORMANCE), audit.getErrorCode());
	}

}
