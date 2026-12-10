package com.lighttrace.api.audit.service;

import java.time.Instant;
import java.util.Map;

/** worker가 돌려준 측정 결과. 메시지 형식(audit.result)과 분리된 service 계층의 입력이다 */
public sealed interface AuditResult {

	String jobId();

	Instant measuredAt();

	/**
	 * @param scores 카테고리 id → 점수(0~1). 값이 null이면 Lighthouse가 점수를 내지 못한 것
	 * @param lhrJson LHR 일부의 JSON 원문. 없으면 null
	 */
	record Succeeded(String jobId, Map<String, Double> scores, String lhrJson, Instant measuredAt)
			implements AuditResult {
	}

	record Failed(String jobId, String errorCode, String errorMessage, Instant measuredAt) implements AuditResult {
	}

}
