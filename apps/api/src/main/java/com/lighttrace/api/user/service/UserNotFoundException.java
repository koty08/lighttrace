package com.lighttrace.api.user.service;

import com.lighttrace.api.common.web.ResourceNotFoundException;

public class UserNotFoundException extends ResourceNotFoundException {

	public UserNotFoundException(long id) {
		super("사용자를 찾을 수 없습니다: " + id);
	}

}
