package com.lighttrace.api.audit.web;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "audits", description = "측정 요청과 결과 조회")
@RestController
@RequestMapping("/api/v1/audits")
class AuditController {

	private final AuditService auditService;

	AuditController(AuditService auditService) {
		this.auditService = auditService;
	}

	@Operation(summary = "측정 요청", description = "URL 하나의 성능·접근성 측정을 요청한다. 로그인이 필요하고, 측정을 요청한 사용자의 것으로 기록한다. 측정은 비동기로 진행되며, Location의 주소로 결과를 조회한다.")
	@ApiResponse(responseCode = "202", description = "측정 작업이 접수됨")
	@ApiResponse(responseCode = "400", description = "URL이 올바르지 않음",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "401", description = "로그인하지 않음",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@PostMapping
	ResponseEntity<AuditResponse> create(@Valid @RequestBody CreateAuditRequest request,
			@CurrentUserId long userId) {
		Audit audit = auditService.request(request.url(), userId);
		var location = ServletUriComponentsBuilder.fromCurrentRequest()
			.path("/{id}")
			.buildAndExpand(audit.getId())
			.toUri();
		return ResponseEntity.accepted().location(location).body(AuditResponse.from(audit));
	}

	@Operation(summary = "측정 조회",
			description = "측정 상태와, 완료됐다면 카테고리별 점수·감점 내역·감점 없는 개선 제안·성능 지표를 돌려준다. 위반 요소 상세는 lighthouse-audits로 따로 조회한다.")
	@ApiResponse(responseCode = "200", description = "측정")
	@ApiResponse(responseCode = "404", description = "없는 측정 ID",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@GetMapping("/{id}")
	AuditResponse get(@PathVariable String id) {
		return AuditResponse.from(auditService.get(id));
	}

	@Operation(summary = "Lighthouse audit 상세 조회",
			description = "측정 결과에 담긴 Lighthouse audit 하나의 설명, 위반 요소(selector·snippet·explanation), details 표를 돌려준다.")
	@ApiResponse(responseCode = "200", description = "Lighthouse audit 상세")
	@ApiResponse(responseCode = "404", description = "없는 측정 ID이거나, 측정 결과에 없는 audit",
			content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
					schema = @Schema(implementation = ProblemDetail.class)))
	@GetMapping("/{id}/lighthouse-audits/{lighthouseAuditId}")
	LighthouseAuditResponse getLighthouseAudit(@PathVariable String id, @PathVariable String lighthouseAuditId) {
		return LighthouseAuditResponse.from(auditService.getLighthouseAudit(id, lighthouseAuditId));
	}

}
