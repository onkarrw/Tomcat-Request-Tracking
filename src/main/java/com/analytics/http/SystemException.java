package com.analytics.http;

import lombok.Getter;

@Getter
public class SystemException extends RuntimeException {

	private final SystemErrorCode errorCode;
	private final Integer httpStatusCode;

	public SystemException(String message, SystemErrorCode errorCode, Integer httpStatusCode) {
		super(message);
		this.errorCode = errorCode;
		this.httpStatusCode = httpStatusCode;
	}

	public SystemException(String message, SystemErrorCode errorCode, Integer httpStatusCode, Throwable cause) {
		super(message, cause);
		this.errorCode = errorCode;
		this.httpStatusCode = httpStatusCode;
	}

	public String getCode() {
		return errorCode.getCode();
	}
}
