package com.lighttrace.api.audit.web;

import com.lighttrace.api.audit.service.KwcagResult;
import com.lighttrace.api.audit.service.KwcagResult.AuditOutcome;
import com.lighttrace.api.audit.service.KwcagResult.ItemStatus;
import com.lighttrace.api.audit.service.KwcagResult.UnmappedReason;
import com.lighttrace.api.kwcag.KwcagCatalog.Relation;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.jspecify.annotations.Nullable;

@Schema(description = "접근성 결과를 KWCAG 검사항목 기준으로 본 것. 조회할 때 매핑을 적용해 계산하므로, 매핑을 고치면 지난 측정의 결과도 바뀐다")
public record KwcagResponse(KwcagStandardResponse standard, KwcagMappingResponse mapping,
		@Schema(description = "측정에 쓴 Lighthouse가 매핑을 확인한 Lighthouse와 메이저 버전이 같은지. 다르면 매핑에 없는 audit이 생기거나 매핑한 audit이 빠질 수 있다")
		boolean lighthouseMajorMatches,
		@Schema(description = "원칙·지침·검사항목 전부 (33개). 원문 순서") List<KwcagPrincipleResponse> principles,
		@Schema(description = "이은 검사항목이 없는 접근성 audit. 측정의 auditRefs 순서")
		List<KwcagUnmappedAuditResponse> unmappedAudits) {

	@Schema(description = "KWCAG 판")
	public record KwcagStandardResponse(@Schema(example = "KS X OT0003:2022") String id,
			@Schema(example = "한국형 웹 콘텐츠 접근성 지침 2.2") String name, @Schema(example = "2.2") String version,
			@Schema(description = "개정일", example = "2022-12-28") String revisedAt) {
	}

	@Schema(description = "적용한 매핑 판")
	public record KwcagMappingResponse(@Schema(description = "매핑 판 (고친 날짜)", example = "2026-12-13") String revision,
			@Schema(description = "매핑을 만들 때 확인한 Lighthouse 버전", example = "13.7.0") String lighthouse,
			@Schema(description = "그 Lighthouse가 쓰는 axe-core 버전", example = "4.14.1") String axeCore) {
	}

	@Schema(description = "KWCAG 원칙")
	public record KwcagPrincipleResponse(@Schema(example = "5") String id, @Schema(example = "인식의 용이성") String name,
			List<KwcagGuidelineResponse> guidelines) {
	}

	@Schema(description = "KWCAG 지침")
	public record KwcagGuidelineResponse(@Schema(example = "5.1") String id, @Schema(example = "대체 텍스트") String name,
			List<KwcagItemResponse> items) {
	}

	@Schema(description = "KWCAG 검사항목 하나와 이 측정에서의 상태")
	public record KwcagItemResponse(@Schema(example = "5.1.1") String id,
			@Schema(example = "적절한 대체 텍스트 제공") String name,
			@Schema(description = "원문의 요구 문장") String requirement,
			@Schema(description = "자동 검사가 확인하는 범위 (코드는 `코드`). 자동 검사가 닿지 않으면 null") @Nullable String automatedScope,
			@Schema(description = """
					VIOLATION: 위반 관계로 이은 audit이 실패했다. \
					ERROR: 위반 관계로 이은 audit 중 오류로 판정하지 못한 것이 있다. \
					REVIEW: 참고 관계로 이은 audit만 실패했다(확인 권장). \
					NO_ISSUE_FOUND: 이은 audit이 통과했고 실패한 것이 없다(검사항목을 지켰다는 뜻은 아니다). \
					NOT_APPLICABLE: 이은 audit이 모두 검사할 요소가 없었다. \
					NOT_CHECKED: 통과·실패를 내는 audit이 이어져 있지 않다(직접 점검). \
					앞에 있는 것이 먼저다""") ItemStatus status,
			@Schema(description = "이 측정에 있는 이은 audit. 위반 관계 먼저, 그 안에서 결과(실패, 오류, 통과, 해당 없음, 직접 확인) 순")
			List<KwcagLinkedAuditResponse> audits) {
	}

	@Schema(description = "검사항목에 이은 audit 하나와 이 측정에서의 결과")
	public record KwcagLinkedAuditResponse(@Schema(example = "image-alt") String id,
			@Schema(description = "직접 쓴 제목 (코드는 `코드`)", example = "이미지의 대체 텍스트(`alt`) 제공") String title,
			@Schema(description = "VIOLATION: 실패하면 검사항목 위반, RELATED: 실패하면 확인 권장") Relation relation,
			@Schema(description = "이은 근거 (axe 태그 또는 KWCAG 해설)", example = "WCAG 1.1.1 (axe 규칙 태그)") String basis,
			@Schema(description = "MANUAL: Lighthouse가 직접 확인하라고 안내하는 audit, INFORMATIVE: 정보만 주는 audit") AuditOutcome outcome,
			@Schema(description = "audit 점수 (0~1). 통과/실패가 없거나 오류면 null") @Nullable Double score,
			@Schema(description = "위반 요소 수. 측정 결과에 details가 저장되지 않았으면 null") @Nullable Integer nodeCount,
			@Schema(description = "접근성 점수에서 깎인 점수 (감점 장부와 같은 값). 가중치가 0이거나 감점이 없으면 null")
			@Nullable Double deduction) {
	}

	@Schema(description = "이은 검사항목이 없는 접근성 audit")
	public record KwcagUnmappedAuditResponse(@Schema(example = "meta-viewport") String id,
			@Schema(description = "매핑에 있으면 직접 쓴 제목, 없으면 Lighthouse 제목") @Nullable String title,
			@Schema(description = "NO_KWCAG_ITEM: 매핑에서 대응 검사항목이 없다고 판단했다(note에 이유). NOT_IN_MAPPING: 매핑을 만든 뒤 Lighthouse에 생긴 audit이다")
			UnmappedReason reason,
			@Schema(description = "매핑에 적은 이유. 매핑에 없는 audit이면 null") @Nullable String note,
			AuditOutcome outcome, @Nullable Double score, @Nullable Integer nodeCount, @Nullable Double deduction) {
	}

	@Schema(description = "접근성 audit 하나가 이어진 KWCAG 검사항목")
	public record KwcagLinkResponse(@Schema(description = "이은 검사항목. 매핑 파일 순서") List<KwcagItemRefResponse> items,
			@Schema(description = "이은 검사항목이 없으면 그 이유(NO_KWCAG_ITEM, NOT_IN_MAPPING). 있으면 null")
			@Nullable UnmappedReason unmappedReason) {

		static @Nullable KwcagLinkResponse from(KwcagResult.@Nullable Link link) {
			return link == null ? null
					: new KwcagLinkResponse(
							link.items().stream().map(i -> new KwcagItemRefResponse(i.id(), i.relation())).toList(),
							link.unmappedReason());
		}

	}

	public record KwcagItemRefResponse(@Schema(example = "5.1.1") String id,
			@Schema(description = "VIOLATION: 실패하면 검사항목 위반, RELATED: 실패하면 확인 권장") Relation relation) {
	}

	static @Nullable KwcagResponse from(@Nullable KwcagResult r) {
		if (r == null) {
			return null;
		}
		return new KwcagResponse(
				new KwcagStandardResponse(r.standard().id(), r.standard().name(), r.standard().version(),
						r.standard().revisedAt()),
				new KwcagMappingResponse(r.mapping().revision(), r.mapping().lighthouse(), r.mapping().axeCore()),
				r.lighthouseMajorMatches(),
				r.principles()
					.stream()
					.map(p -> new KwcagPrincipleResponse(p.id(), p.name(), p.guidelines()
						.stream()
						.map(g -> new KwcagGuidelineResponse(g.id(), g.name(), g.items()
							.stream()
							.map(i -> new KwcagItemResponse(i.id(), i.name(), i.requirement(), i.automatedScope(),
									i.status(),
									i.audits()
										.stream()
										.map(a -> new KwcagLinkedAuditResponse(a.id(), a.title(), a.relation(), a.basis(),
												a.outcome(), a.score(), a.nodeCount(), a.deduction()))
										.toList()))
							.toList()))
						.toList()))
					.toList(),
				r.unmappedAudits()
					.stream()
					.map(u -> new KwcagUnmappedAuditResponse(u.id(), u.title(), u.reason(), u.note(), u.outcome(),
							u.score(), u.nodeCount(), u.deduction()))
					.toList());
	}

}
