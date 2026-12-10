package com.lighttrace.api.audit.web;

import com.lighttrace.api.audit.service.LighthouseAuditDetail;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.jspecify.annotations.Nullable;

@Schema(description = "측정 결과에 담긴 Lighthouse audit 하나의 상세")
public record LighthouseAuditResponse(@Schema(example = "image-alt") String id, @Nullable String title,
		@Schema(description = "왜 문제인지 설명하는 Lighthouse 문구. 마크다운 링크([글자](주소))와 코드(`코드`)를 담는다")
		@Nullable String description,
		@Schema(description = "audit 점수 (0~1). 통과/실패가 없거나 오류면 null") @Nullable Double score,
		@Schema(example = "binary") @Nullable String scoreDisplayMode, @Nullable String displayValue,
		@Schema(description = "위반 요소. details 표 한 행에서 처음 나오는 요소 하나씩") List<NodeResponse> nodes,
		@Schema(description = "위반 요소만으로 이루어지지 않은 details 표 (성능 audit의 리소스 목록 등)") List<TableResponse> tables) {

	@Schema(description = "위반 요소")
	public record NodeResponse(@Schema(example = "body > img.product-thumb") @Nullable String selector,
			@Schema(example = "<img class=\"product-thumb\" src=\"a.png\">") @Nullable String snippet,
			@Schema(description = "무엇을 고쳐야 하는지 (axe 설명)") @Nullable String explanation,
			@Schema(description = "요소를 사람이 알아볼 수 있게 줄인 이름") @Nullable String nodeLabel) {
	}

	@Schema(description = "details 표")
	public record TableResponse(List<HeadingResponse> headings,
			@Schema(description = "행마다 headings와 같은 순서의 칸") List<List<CellResponse>> rows) {
	}

	public record HeadingResponse(@Schema(description = "항목 키. 하위 항목 전용 열이면 null") @Nullable String key,
			@Nullable String label, @Schema(example = "bytes") @Nullable String valueType) {
	}

	@Schema(description = "표 칸 하나. 숫자 값(ms, timespanMs, bytes, numeric)은 number에, 나머지는 text에 둔다")
	public record CellResponse(@Schema(description = "값의 종류 (Lighthouse ItemValueType)", example = "url") @Nullable String type,
			@Nullable String text, @Nullable Double number) {
	}

	static LighthouseAuditResponse from(LighthouseAuditDetail d) {
		return new LighthouseAuditResponse(d.id(), d.title(), d.description(), d.score(), d.scoreDisplayMode(),
				d.displayValue(),
				d.nodes()
					.stream()
					.map(n -> new NodeResponse(n.selector(), n.snippet(), n.explanation(), n.nodeLabel()))
					.toList(),
				d.tables()
					.stream()
					.map(t -> new TableResponse(
							t.headings()
								.stream()
								.map(h -> new HeadingResponse(h.key(), h.label(), h.valueType()))
								.toList(),
							t.rows()
								.stream()
								.map(row -> row.stream()
									.map(c -> new CellResponse(c.type(), c.text(), c.number()))
									.toList())
								.toList()))
					.toList());
	}

}
