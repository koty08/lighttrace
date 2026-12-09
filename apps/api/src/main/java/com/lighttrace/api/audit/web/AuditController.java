package com.lighttrace.api.audit.web;

import com.lighttrace.api.audit.domain.Audit;
import com.lighttrace.api.audit.service.AuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

	@Operation(summary = "측정 요청", description = "URL 하나의 접근성 측정을 요청한다. 측정은 비동기로 진행되며, Location의 주소로 결과를 조회한다.")
	@ApiResponse(responseCode = "202", description = "측정 작업이 접수됨")
	@ApiResponse(responseCode = "400", description = "URL이 올바르지 않음")
	@PostMapping
	ResponseEntity<AuditResponse> create(@Valid @RequestBody CreateAuditRequest request) {
		Audit audit = auditService.request(request.url());
		var location = ServletUriComponentsBuilder.fromCurrentRequest()
			.path("/{id}")
			.buildAndExpand(audit.getId())
			.toUri();
		return ResponseEntity.accepted().location(location).body(AuditResponse.from(audit));
	}

	@Operation(summary = "측정 조회", description = "측정 상태와, 완료됐다면 점수와 통과하지 못한 audit 목록을 돌려준다.")
	@ApiResponse(responseCode = "200", description = "측정")
	@ApiResponse(responseCode = "404", description = "없는 측정 ID")
	@GetMapping("/{id}")
	AuditResponse get(@PathVariable String id) {
		return AuditResponse.from(auditService.get(id));
	}

}
