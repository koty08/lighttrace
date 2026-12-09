package com.lighttrace.api.audit.service;

import com.lighttrace.api.audit.domain.Audit;
import java.util.List;

/**
 * 측정 상세 조회 결과.
 *
 * @param failedAudits 통과하지 못한 Lighthouse audit. 결과가 없거나 LHR이 없으면 빈 목록
 */
public record AuditDetail(Audit audit, List<FailedAudit> failedAudits) {

	/**
	 * @param nodeCount 위반한 요소 수 (audit details의 items 수)
	 */
	public record FailedAudit(String id, String title, Double score, String scoreDisplayMode, int nodeCount) {
	}

}
