package com.analytics.http;

public class SystemException extends RuntimeException {

	private final SystemErrorCode errorCode;
	private final Integer httpStatusCode;

	public SystemException(String message, SystemErrorCode errorCode, Integer httpStatusCode) {
		super(message);
		this.errorCode = errorCode;
		this.httpStatusCode = httpStatusCode;
	}

	public SystemErrorCode getErrorCode() {
		return errorCode;
	}

	public Integer getHttpStatusCode() {
		return httpStatusCode;
	}
}
