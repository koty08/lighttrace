package com.lighttrace.api.audit.web;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.domain.AuditStatus;
import com.lighttrace.api.audit.service.AuditDetail;
import com.lighttrace.api.audit.web.KwcagResponse.KwcagLinkResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

@Schema(description = "측정 1건")
public record AuditResponse(
		@Schema(description = "측정 ID (ULID)", example = "01JF3K8Z5Q9X7V2M4N6P8R0T1W") String id,
		@Schema(description = "측정한 페이지 주소") String url,
		@Schema(description = "PENDING: 측정 중, COMPLETED: 완료, FAILED: 측정 불가") AuditStatus status,
		Instant requestedAt,
		@Schema(description = "측정이 끝난 시각. PENDING이면 null") @Nullable Instant measuredAt,
		@Schema(description = "카테고리별 점수 (0~1). COMPLETED가 아니면 null",
				example = "{\"performance\": 0.82, \"accessibility\": 0.91}") @Nullable Map<String, Double> scores,
		@Schema(description = "측정에 쓴 Lighthouse 버전. 측정 결과가 없으면 null",
				example = "13.7.0") @Nullable String lighthouseVersion,
		@Schema(description = "카테고리별 리포트 (감점 내역, 감점 없는 개선 제안, 성능 지표). 접근성, 성능, 그 밖의 카테고리(id 순) 순서지만 특정 카테고리는 id로 찾는다. 측정 결과가 없으면 빈 목록")
		List<CategoryResponse> categories,
		@Schema(description = "접근성 결과를 KWCAG 검사항목 기준으로 본 것. 측정 결과가 없거나 접근성 카테고리가 없으면 null")
		@Nullable KwcagResponse kwcag,
		@Schema(description = "FAILED일 때 실패 원인") @Nullable ErrorResponse error) {

	@Schema(description = "카테고리 하나의 리포트")
	public record CategoryResponse(@Schema(example = "accessibility") String id,
			@Schema(description = "Lighthouse 카테고리 이름", example = "접근성") @Nullable String title,
			@Schema(description = "카테고리 점수 (0~1). 가중치가 있는 audit 중 하나라도 점수를 내지 못하면 null",
					example = "0.82") @Nullable Double score,
			@Schema(description = "가중치가 있고 만점인 audit 수") int passedCount,
			@Schema(description = "감점 내역. 가중치가 있고 만점이 아닌 audit, 감점이 큰 순") List<DeductionResponse> deductions,
			@Schema(description = "감점 없는 개선 제안. 가중치가 0이고 통과하지 못한 audit") List<SuggestionResponse> suggestions,
			@Schema(description = "성능 지표 (FCP, LCP, TBT, CLS, SI). 성능 카테고리가 아니면 빈 목록") List<MetricResponse> metrics) {

		static CategoryResponse from(AuditDetail.CategoryReport c) {
			return new CategoryResponse(c.id(), c.title(), c.score(), c.passedCount(),
					c.deductions().stream().map(DeductionResponse::from).toList(),
					c.suggestions().stream().map(SuggestionResponse::from).toList(),
					c.metrics().stream().map(MetricResponse::from).toList());
		}

	}

	@Schema(description = "감점 내역 한 줄")
	public record DeductionResponse(@Schema(example = "image-alt") String id,
			@Schema(description = "접근성 audit이면 KWCAG 매핑에 직접 쓴 제목(코드는 `코드`), 아니면 Lighthouse 제목") @Nullable String title,
			@Schema(description = "audit 점수 (0~1). 오류로 점수를 내지 못하면 null") @Nullable Double score,
			@Schema(example = "binary") @Nullable String scoreDisplayMode,
			@Schema(description = "카테고리 안에서의 가중치 (LHR auditRefs)", example = "10") double weight,
			@Schema(description = "감점 = 100 × weight × (1 − score) ÷ 카테고리 weight 합계. 반올림하지 않은 값이며, score가 null이면 null",
					example = "6.122448979591836") @Nullable Double deduction,
			@Schema(description = "위반한 요소 수") int nodeCount,
			@Schema(description = "Lighthouse가 보여 주는 값 (예: 2.3초)") @Nullable String displayValue,
			@Schema(description = "접근성 audit이면 이어진 KWCAG 검사항목, 아니면 null") @Nullable KwcagLinkResponse kwcag) {

		static DeductionResponse from(AuditDetail.Deduction d) {
			return new DeductionResponse(d.id(), d.title(), d.score(), d.scoreDisplayMode(), d.weight(),
					d.deduction(), d.nodeCount(), d.displayValue(), KwcagLinkResponse.from(d.kwcag()));
		}

	}

	@Schema(description = "감점 없는 개선 제안 한 줄")
	public record SuggestionResponse(@Schema(example = "image-delivery-insight") String id,
			@Schema(description = "접근성 audit이면 KWCAG 매핑에 직접 쓴 제목(코드는 `코드`), 아니면 Lighthouse 제목") @Nullable String title,
			Double score, @Schema(example = "metricSavings") String scoreDisplayMode,
			@Schema(description = "위반한 요소 수") int nodeCount, @Nullable String displayValue,
			@Schema(description = "접근성 audit이면 이어진 KWCAG 검사항목, 아니면 null") @Nullable KwcagLinkResponse kwcag) {

		static SuggestionResponse from(AuditDetail.Suggestion s) {
			return new SuggestionResponse(s.id(), s.title(), s.score(), s.scoreDisplayMode(), s.nodeCount(),
					s.displayValue(), KwcagLinkResponse.from(s.kwcag()));
		}

	}

	@Schema(description = "성능 지표")
	public record MetricResponse(@Schema(example = "largest-contentful-paint") String id, @Nullable String title,
			@Schema(description = "지표 값", example = "2345.6") @Nullable Double numericValue,
			@Schema(example = "millisecond") @Nullable String numericUnit,
			@Schema(example = "2.3초") @Nullable String displayValue,
			@Schema(description = "지표 점수 (0~1)") @Nullable Double score) {

		static MetricResponse from(AuditDetail.Metric m) {
			return new MetricResponse(m.id(), m.title(), m.numericValue(), m.numericUnit(), m.displayValue(),
					m.score());
		}

	}

	public record ErrorResponse(@Schema(example = "BLOCKED_URL") String code, String message) {
	}

	static AuditResponse from(Audit audit) {
		return from(new AuditDetail(audit, null, List.of(), null));
	}

	static AuditResponse from(AuditDetail detail) {
		Audit audit = detail.audit();
		boolean completed = audit.getStatus() == AuditStatus.COMPLETED;
		ErrorResponse error = audit.getStatus() == AuditStatus.FAILED
				? new ErrorResponse(audit.getErrorCode(), audit.getErrorMessage()) : null;
		return new AuditResponse(audit.getId(), audit.getUrl(), audit.getStatus(), audit.getRequestedAt(),
				audit.getMeasuredAt(), completed ? audit.scores() : null, detail.lighthouseVersion(),
				detail.categories().stream().map(CategoryResponse::from).toList(), KwcagResponse.from(detail.kwcag()),
				error);
	}

}
