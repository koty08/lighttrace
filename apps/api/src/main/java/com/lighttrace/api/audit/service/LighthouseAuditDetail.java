package com.lighttrace.api.audit.service;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 측정 결과에 담긴 Lighthouse audit 하나의 상세. 감점 장부에서 행을 펼칠 때 따로 조회한다.
 *
 * @param title 접근성 audit이면 KWCAG 매핑에 직접 쓴 제목, 아니면 Lighthouse 제목
 * @param description 왜 문제인지 설명하는 Lighthouse 문구 (마크다운 링크·코드 포함). 접근성 audit도 Lighthouse 것을 그대로 쓴다
 * @param nodes details에서 찾은 요소. 표 한 행에서 처음 나오는 요소 하나씩과, 표 밖에 놓인 요소(LCP 요소 등)
 * @param tables 위반 요소만으로 이루어지지 않은 details 표 (성능 audit의 리소스 목록 등)
 * @param contributors 성능 지표 audit이면 그 지표에 영향을 준 audit. 지표가 아니면 null
 * @param kwcag 접근성 audit이면 이어진 KWCAG 검사항목, 아니면 null
 */
public record LighthouseAuditDetail(String id, String title, String description, Double score,
		String scoreDisplayMode, String displayValue, List<Node> nodes, List<Table> tables,
		MetricContributors contributors, KwcagResult.@Nullable Link kwcag) {

	/**
	 * 성능 지표에 영향을 준 audit. Lighthouse 리포트의 지표 필터와 같은 기준으로 고른다 (docs/architecture.md 4.10).
	 *
	 * @param acronym 지표 약칭 (LCP 등). audit의 metricSavings 키
	 * @param recorded 측정 결과에 metricSavings가 저장돼 있는지. 저장하기 전의 측정이면 false이고 audits는 비어 있다
	 * @param audits 이 지표를 줄일 수 있는 양이 큰 순, 같으면 점수가 낮은 순
	 */
	public record MetricContributors(String acronym, boolean recorded, List<Contributor> audits) {
	}

	/**
	 * @param savings 이 지표를 줄일 수 있는 양. LCP·FCP·TBT는 밀리초, CLS는 이동 점수다. 0이면 관련은 있지만 Lighthouse가 양을
	 * 추정하지 않은 것이다
	 */
	public record Contributor(String id, String title, Double score, String scoreDisplayMode, double savings,
			String displayValue) {
	}

	public record Node(String selector, String snippet, String explanation, String nodeLabel) {
	}

	/**
	 * @param rows 행마다 headings와 같은 순서의 칸
	 */
	public record Table(List<Heading> headings, List<List<Cell>> rows) {
	}

	public record Heading(String key, String label, String valueType) {
	}

	/**
	 * details 값 하나. 숫자 값(ms, bytes, numeric 등)은 number에, 나머지는 보여 줄 글자로 text에 둔다.
	 *
	 * @param type 값의 종류 (Lighthouse ItemValueType). 값이 직접 type을 가지면 그것을, 아니면 열의 valueType
	 */
	public record Cell(String type, String text, Double number) {

		static final Cell EMPTY = new Cell(null, null, null);

	}

}
