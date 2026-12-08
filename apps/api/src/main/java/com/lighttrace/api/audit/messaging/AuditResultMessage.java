package com.lighttrace.api.audit.messaging;

import com.lighttrace.api.audit.service.AuditResult;
import java.time.Instant;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** audit.result v1 (packages/schema/schemas/audit.result.v1.schema.json) */
public record AuditResultMessage(int version, String jobId, Status status, Map<String, Double> scores,
		JsonNode lhr, Error error, Instant measuredAt) {

	public static final int VERSION = 1;

	public enum Status {

		SUCCESS, FAILED

	}

	public record Error(String code, String message) {
	}

	/** service 계층의 입력으로 바꾼다. 스키마가 보장하는 필드 조합이 아니면 IllegalArgumentException */
	public AuditResult toAuditResult() {
		if (version != VERSION) {
			throw new IllegalArgumentException("지원하지 않는 audit.result 버전입니다: " + version);
		}
		if (jobId == null || status == null || measuredAt == null) {
			throw new IllegalArgumentException("audit.result에 필수 필드가 없습니다: " + this);
		}
		return switch (status) {
			case SUCCESS -> {
				if (scores == null) {
					throw new IllegalArgumentException("SUCCESS 결과에 scores가 없습니다: " + jobId);
				}
				yield new AuditResult.Succeeded(jobId, scores, lhr == null ? null : lhr.toString(), measuredAt);
			}
			case FAILED -> {
				if (error == null) {
					throw new IllegalArgumentException("FAILED 결과에 error가 없습니다: " + jobId);
				}
				yield new AuditResult.Failed(jobId, error.code(), error.message(), measuredAt);
			}
		};
	}

}
