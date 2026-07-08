package com.analytics.exception;

import com.analytics.http.SystemErrorCode;
import lombok.Getter;

/**
 * Domain / business failure with a stable error code for clients and logs.
 */
@Getter
public class BusinessException extends RuntimeException {

	private final SystemErrorCode errorCode;
	private final Integer httpStatusCode;

	public BusinessException(String message, SystemErrorCode errorCode, Integer httpStatusCode) {
		super(message);
		this.errorCode = errorCode;
		this.httpStatusCode = httpStatusCode;
	}

	public BusinessException(String message, SystemErrorCode errorCode, Integer httpStatusCode, Throwable cause) {
		super(message, cause);
		this.errorCode = errorCode;
		this.httpStatusCode = httpStatusCode;
	}

	public String getCode() {
		return errorCode.getCode();
	}
}
