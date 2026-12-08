package com.lighttrace.api.audit.domain;

public enum AuditStatus {

	/** 작업을 발행했고 결과를 기다리는 중 */
	PENDING,

	/** 측정 결과를 받았다 */
	COMPLETED,

	/** 재시도해도 소용없는 이유로 측정하지 못했다 */
	FAILED

}
