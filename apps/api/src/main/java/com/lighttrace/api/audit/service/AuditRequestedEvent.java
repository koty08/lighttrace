package com.lighttrace.api.audit.service;

import java.time.Instant;
import java.util.List;

/** 측정 요청이 저장됐다. 트랜잭션이 커밋된 뒤 audit.request로 발행된다 */
public record AuditRequestedEvent(String jobId, String url, List<String> categories, Instant requestedAt) {

}
