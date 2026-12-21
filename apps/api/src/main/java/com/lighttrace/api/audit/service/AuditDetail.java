package com.lighttrace.api.audit.service;

import com.lighttrace.api.audit.domain.Audit;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 측정 상세 조회 결과. 계산 방식은 docs/architecture.md 4.10.
 *
 * @param lighthouseVersion 측정에 쓴 Lighthouse 버전. LHR이 없으면(PENDING·FAILED) null
 * @param categories LHR에 있는 카테고리별 리포트. 접근성, 성능, 그 밖의 카테고리(id 순) 순서. LHR이 없으면 빈 목록
 * @param kwcag 접근성 결과를 KWCAG 검사항목 기준으로 본 것 (4.12). LHR이 없거나 접근성 카테고리가 없으면 null
 */
public record AuditDetail(Audit audit, @Nullable String lighthouseVersion, List<CategoryReport> categories,
		@Nullable KwcagResult kwcag) {

	/**
	 * @param score 카테고리 점수 (0~1). 가중치가 있는 audit 중 하나라도 점수를 내지 못하면 null
	 * @param passedCount 가중치가 있고 만점인 audit 수
	 * @param deductions 가중치가 있고 만점이 아닌 audit. 감점이 큰 순
	 * @param suggestions 가중치가 0이라 감점은 없지만 통과하지 못한 audit (insight·진단). LHR 순서
	 * @param metrics 성능 지표 (metrics 그룹 audit). 성능 카테고리가 아니면 빈 목록
	 */
	public record CategoryReport(String id, String title, Double score, int passedCount, List<Deduction> deductions,
			List<Suggestion> suggestions, List<Metric> metrics) {
	}

	/**
	 * @param score audit 점수 (0~1). 오류로 점수를 내지 못하면 null
	 * @param weight 카테고리 안에서의 가중치 (LHR auditRefs)
	 * @param deduction 감점 = 100 × weight × (1 − score) ÷ 카테고리 weight 합계. score가 null이면 null
	 * @param title 접근성 audit이면 KWCAG 매핑에 직접 쓴 제목, 아니면 Lighthouse 제목
	 * @param nodeCount details에서 찾은 위반 요소 수
	 * @param kwcag 접근성 audit이면 이어진 KWCAG 검사항목, 아니면 null
	 */
	public record Deduction(String id, String title, Double score, String scoreDisplayMode, double weight,
			Double deduction, int nodeCount, String displayValue, KwcagResult.@Nullable Link kwcag) {
	}

	/**
	 * @param title 접근성 audit이면 KWCAG 매핑에 직접 쓴 제목, 아니면 Lighthouse 제목
	 * @param kwcag 접근성 audit이면 이어진 KWCAG 검사항목, 아니면 null
	 */
	public record Suggestion(String id, String title, Double score, String scoreDisplayMode, int nodeCount,
			String displayValue, KwcagResult.@Nullable Link kwcag) {
	}

	public record Metric(String id, String title, Double numericValue, String numericUnit, String displayValue,
			Double score) {
	}

}
