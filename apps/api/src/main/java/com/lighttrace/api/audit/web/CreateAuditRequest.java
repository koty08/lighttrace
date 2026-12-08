package com.lighttrace.api.audit.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 측정 요청. 지금은 스킴(http/https)과 길이만 검사한다. 사설 IP 차단 등 SSRF 검사는 3단계에서 common의 URL 검증기로 추가한다.
 */
public record CreateAuditRequest(
		@Schema(description = "측정할 페이지 주소 (http/https)", example = "https://example.com")
		@NotBlank(message = "url은 필수입니다")
		@Size(max = 2048, message = "url은 2048자 이하여야 합니다")
		@Pattern(regexp = "^https?://\\S+$", message = "http 또는 https 주소여야 합니다")
		String url) {

}
