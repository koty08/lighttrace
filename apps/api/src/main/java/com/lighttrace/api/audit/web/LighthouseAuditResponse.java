package com.lighttrace.api.audit.web;

import com.lighttrace.api.audit.service.LighthouseAuditDetail;
import com.lighttrace.api.audit.web.KwcagResponse.KwcagLinkResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.jspecify.annotations.Nullable;

@Schema(description = "측정 결과에 담긴 Lighthouse audit 하나의 상세")
public record LighthouseAuditResponse(@Schema(example = "image-alt") String id,
		@Schema(description = "접근성 audit이면 KWCAG 매핑에 직접 쓴 제목(코드는 `코드`), 아니면 Lighthouse 제목") @Nullable String title,
		@Schema(description = "왜 문제인지 설명하는 Lighthouse 문구. 마크다운 링크([글자](주소))와 코드(`코드`)를 담는다. 접근성 audit도 Lighthouse 것을 그대로 쓴다")
		@Nullable String description,
		@Schema(description = "audit 점수 (0~1). 통과/실패가 없거나 오류면 null") @Nullable Double score,
		@Schema(example = "binary") @Nullable String scoreDisplayMode, @Nullable String displayValue,
		@Schema(description = "details에서 찾은 요소. 표 한 행에서 처음 나오는 요소 하나씩과, 표 밖에 놓인 요소(LCP 요소 등). 접근성 audit이면 위반 요소, 성능 audit이면 관련 요소다") List<NodeResponse> nodes,
		@Schema(description = "위반 요소만으로 이루어지지 않은 details 표 (성능 audit의 리소스 목록 등)") List<TableResponse> tables,
		@Schema(description = "성능 지표 audit이면 그 지표에 영향을 준 audit. 지표가 아니면 null")
		@Nullable MetricContributorsResponse contributors,
		@Schema(description = "접근성 audit이면 이어진 KWCAG 검사항목, 아니면 null") @Nullable KwcagLinkResponse kwcag) {

	@Schema(description = "성능 지표에 영향을 준 audit (Lighthouse 리포트의 지표 필터와 같은 기준)")
	public record MetricContributorsResponse(
			@Schema(description = "지표 약칭. audit의 metricSavings 키", example = "LCP") String acronym,
			@Schema(description = "측정 결과에 지표별 원인 정보(metricSavings)가 저장돼 있는지. 저장하기 전의 측정이면 false이고 audits는 비어 있다") boolean recorded,
			@Schema(description = "이 지표를 줄일 수 있는 양이 큰 순, 같으면 점수가 낮은 순") List<ContributorResponse> audits) {
	}

	@Schema(description = "지표에 영향을 준 audit 하나")
	public record ContributorResponse(@Schema(example = "render-blocking-insight") String id, @Nullable String title,
			@Schema(description = "audit 점수 (0~1). Lighthouse는 informative audit의 점수를 1로 둔다. 점수를 내지 못했으면 null") @Nullable Double score,
			@Schema(example = "metricSavings") @Nullable String scoreDisplayMode,
			@Schema(description = "이 지표를 줄일 수 있는 양. LCP·FCP·TBT는 밀리초, CLS는 이동 점수. 0이면 관련은 있지만 양을 추정하지 않은 것", example = "1850") double savings,
			@Nullable String displayValue) {
	}

	@Schema(description = "details의 요소 하나 (접근성 audit의 위반 요소, 성능 audit의 LCP 요소 등)")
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
					.toList(),
				d.contributors() == null ? null
						: new MetricContributorsResponse(d.contributors().acronym(), d.contributors().recorded(),
								d.contributors()
									.audits()
									.stream()
									.map(c -> new ContributorResponse(c.id(), c.title(), c.score(), c.scoreDisplayMode(),
											c.savings(), c.displayValue()))
									.toList()),
				KwcagLinkResponse.from(d.kwcag()));
	}

}
