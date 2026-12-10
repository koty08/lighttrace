package com.lighttrace.api.audit.service;

import com.lighttrace.api.common.web.ResourceNotFoundException;

public class LighthouseAuditNotFoundException extends ResourceNotFoundException {

	public LighthouseAuditNotFoundException(String id, String lighthouseAuditId) {
		super("측정 결과에 없는 항목입니다: " + lighthouseAuditId + " (측정 " + id + ")");
	}

}
