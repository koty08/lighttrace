package com.lighttrace.api.audit.service;

import com.lighttrace.api.kwcag.KwcagCatalog.Mapping;
import com.lighttrace.api.kwcag.KwcagCatalog.Relation;
import com.lighttrace.api.kwcag.KwcagCatalog.Standard;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 측정의 접근성 결과를 KWCAG 검사항목 기준으로 본 것. 조회할 때 매핑을 적용해 계산한다 (docs/architecture.md 4.12).
 *
 * @param mapping 적용한 매핑 판. 매핑을 고치면 지난 측정의 결과도 바뀌므로 함께 보여 준다
 * @param lighthouseMajorMatches 측정에 쓴 Lighthouse가 매핑을 확인한 Lighthouse와 메이저 버전이 같은지
 * @param principles 원칙·지침·검사항목 전부. 원문 순서
 * @param unmappedAudits 이은 검사항목이 없는 접근성 audit. 측정의 auditRefs 순서
 */
public record KwcagResult(Standard standard, Mapping mapping, boolean lighthouseMajorMatches,
		List<Principle> principles, List<UnmappedAudit> unmappedAudits) {

	public record Principle(String id, String name, List<Guideline> guidelines) {
	}

	public record Guideline(String id, String name, List<Item> items) {
	}

	/**
	 * @param requirement 원문의 요구 문장
	 * @param automatedScope 자동 검사가 확인하는 범위. 자동 검사가 닿지 않으면 null
	 * @param audits 이 측정에 있는 이은 audit. 위반 관계 먼저, 그 안에서 결과(실패, 오류, 통과, 해당 없음, 직접 확인) 순
	 */
	public record Item(String id, String name, String requirement, @Nullable String automatedScope,
			ItemStatus status, List<LinkedAudit> audits) {
	}

	/**
	 * @param title 직접 쓴 제목
	 * @param basis 이은 근거
	 * @param nodeCount 위반 요소 수. details가 저장되지 않았으면(hidden 그룹 audit 등) null
	 * @param deduction 접근성 점수에서 깎인 점수 (감점 장부와 같은 값). 가중치가 0이거나 감점이 없으면 null
	 */
	public record LinkedAudit(String id, String title, Relation relation, String basis, AuditOutcome outcome,
			@Nullable Double score, @Nullable Integer nodeCount, @Nullable Double deduction) {
	}

	/**
	 * @param title 매핑에 있으면 직접 쓴 제목, 없으면 Lighthouse 제목
	 * @param note 매핑에 적은 이유. 매핑에 없는 audit이면 null
	 */
	public record UnmappedAudit(String id, @Nullable String title, UnmappedReason reason, @Nullable String note,
			AuditOutcome outcome, @Nullable Double score, @Nullable Integer nodeCount, @Nullable Double deduction) {
	}

	/**
	 * 접근성 audit 하나가 이어진 검사항목. 감점 장부 행과 audit 상세에 붙는다.
	 *
	 * @param items 이은 검사항목. 매핑 파일 순서
	 * @param unmappedReason 이은 검사항목이 없으면 그 이유. 있으면 null
	 */
	public record Link(List<ItemRef> items, @Nullable UnmappedReason unmappedReason) {
	}

	public record ItemRef(String id, Relation relation) {
	}

	/**
	 * 검사항목의 상태. 위에 있는 것이 먼저다(위반 audit이 하나라도 실패하면 다른 audit과 관계없이 VIOLATION).
	 * Lighthouse가 직접 확인하라고 안내하는 audit(manual), 정보만 주는 audit, 참고 관계 audit의 오류는 상태에 영향을 주지 않는다.
	 */
	public enum ItemStatus {

		/** 위반 관계로 이은 audit이 실패했다 */
		VIOLATION,

		/** 위반 관계로 이은 audit 중 오류로 판정하지 못한 것이 있다. 그래서 위반이 없다고 말할 수 없다 */
		ERROR,

		/** 참고 관계로 이은 audit만 실패했다. 확인을 권한다 */
		REVIEW,

		/** 이은 audit이 하나 이상 통과했고 실패한 것은 없다. 검사항목을 지켰다는 뜻은 아니다 */
		NO_ISSUE_FOUND,

		/** 이은 audit이 모두 해당 요소가 없어 검사하지 않았다 (예: 표가 없는 페이지의 5.3.1) */
		NOT_APPLICABLE,

		/** 통과·실패를 내는 audit이 이어져 있지 않다. 사람이 직접 점검해야 한다 */
		NOT_CHECKED

	}

	/** 이 측정에서 audit 하나의 결과 (Lighthouse scoreDisplayMode와 점수로 정한다) */
	public enum AuditOutcome {

		FAILED,

		/** 오류로 점수를 내지 못했다 */
		ERROR,

		PASSED,

		/** 검사할 요소가 페이지에 없다 */
		NOT_APPLICABLE,

		/** Lighthouse가 직접 확인하라고 안내하는 audit. 통과·실패가 없다 */
		MANUAL,

		/** 정보만 주는 audit. 통과·실패가 없다 */
		INFORMATIVE

	}

	public enum UnmappedReason {

		/** 매핑에서 대응 검사항목이 없다고 판단했다 (note에 이유) */
		NO_KWCAG_ITEM,

		/** 매핑에 아예 없다. 매핑을 만든 뒤 Lighthouse에 생긴 audit이다 */
		NOT_IN_MAPPING

	}

}
