package com.lighttrace.api.audit.messaging;

import java.time.Instant;
import java.util.List;

/** audit.request v1 (packages/schema/schemas/audit.request.v1.schema.json) */
public record AuditRequestMessage(int version, String jobId, String url, List<String> categories,
		Instant requestedAt) {

	public static final int VERSION = 1;

	public static AuditRequestMessage of(String jobId, String url, List<String> categories, Instant requestedAt) {
		return new AuditRequestMessage(VERSION, jobId, url, categories, requestedAt);
	}

}
