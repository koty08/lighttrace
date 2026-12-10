package com.lighttrace.api.audit.service;

import java.util.List;

/**
 * 측정 결과에 담긴 Lighthouse audit 하나의 상세. 감점 장부에서 행을 펼칠 때 따로 조회한다.
 *
 * @param description 왜 문제인지 설명하는 Lighthouse 문구 (마크다운 링크·코드 포함)
 * @param nodes details에서 찾은 위반 요소. 표 한 행에서 처음 나오는 요소 하나씩
 * @param tables 위반 요소만으로 이루어지지 않은 details 표 (성능 audit의 리소스 목록 등)
 */
public record LighthouseAuditDetail(String id, String title, String description, Double score,
		String scoreDisplayMode, String displayValue, List<Node> nodes, List<Table> tables) {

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
