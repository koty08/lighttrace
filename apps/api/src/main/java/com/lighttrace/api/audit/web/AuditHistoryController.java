package com.lighttrace.api.audit.web;

import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "audit-history", description = "로그인한 사용자의 측정 기록")
@RestController
@RequestMapping("/api/v1/me/audits")
class AuditHistoryController {

	private final AuditService auditService;

	AuditHistoryController(AuditService auditService) {
		this.auditService = auditService;
	}

	@Operation(summary = "내 최근 측정", description = "내가 요청한 측정을 최근 것부터 20건까지 돌려준다. 기록에서 지운 측정은 빠진다.")
	@ApiResponse(responseCode = "200", description = "최근 측정 (요청한 시각의 역순). 없으면 빈 목록")
	@ApiResponse(responseCode = "401", description = "로그인하지 않음",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@GetMapping
	List<AuditHistoryResponse> list(@CurrentUserId long userId) {
		return auditService.history(userId).stream().map(AuditHistoryResponse::from).toList();
	}

	@Operation(summary = "내 기록에서 지우기",
			description = "내 최근 측정에서만 뺀다. 측정은 남아 있어 리포트 링크가 계속 열린다. 이미 지운 측정을 다시 지워도 204다.")
	@ApiResponse(responseCode = "204", description = "기록에서 지움")
	@ApiResponse(responseCode = "401", description = "로그인하지 않음",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "없는 측정 ID이거나 내가 요청한 측정이 아님",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@DeleteMapping("/{id}")
	ResponseEntity<Void> remove(@PathVariable String id, @CurrentUserId long userId) {
		auditService.removeFromHistory(id, userId);
		return ResponseEntity.noContent().build();
	}

}
