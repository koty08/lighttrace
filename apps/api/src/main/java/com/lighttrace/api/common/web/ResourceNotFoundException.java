package com.lighttrace.api.common.web;

/** 요청한 리소스가 없을 때 던진다. {@link GlobalExceptionHandler}가 404 ProblemDetail로 바꾼다 */
public class ResourceNotFoundException extends RuntimeException {

	public ResourceNotFoundException(String message) {
		super(message);
	}

}
