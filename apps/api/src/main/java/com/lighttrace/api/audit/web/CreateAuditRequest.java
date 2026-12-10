package com.lighttrace.api.audit.web;

import com.lighttrace.api.common.url.PublicUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 측정 요청. 스킴(http/https)과 길이에 더해, 내부망·로컬 주소로 연결되지 않는지 검사한다 ({@link PublicUrl}).
 */
public record CreateAuditRequest(
		@Schema(description = "측정할 페이지 주소 (http/https, 공개 주소만)", example = "https://example.com")
		@NotBlank(message = "url은 필수입니다")
		@Size(max = 2048, message = "url은 2048자 이하여야 합니다")
		@Pattern(regexp = "^https?://\\S+$", message = "http 또는 https 주소여야 합니다")
		@PublicUrl
		String url) {

}
