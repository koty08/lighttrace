package com.lighttrace.api.audit.service;

import com.lighttrace.api.common.web.ResourceNotFoundException;

public class AuditNotFoundException extends ResourceNotFoundException {

	public AuditNotFoundException(String id) {
		super("측정을 찾을 수 없습니다: " + id);
	}

}
