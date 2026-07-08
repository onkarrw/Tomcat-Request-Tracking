package com.analytics.http;

import lombok.Getter;

@Getter
public enum SystemErrorCode {
	HTTP_ERROR("SYS_001"),
	INVALID_CREDENTIALS("AUTH_001"),
	OAUTH_INVALID_STATE("AUTH_002"),
	OAUTH_TOKEN_EXCHANGE_FAILED("AUTH_003"),
	OAUTH_USERINFO_FAILED("AUTH_004"),
	OAUTH_CONFIG_ERROR("AUTH_005"),
	JWT_SIGNING_FAILED("AUTH_006"),
	JWT_INVALID("AUTH_007"),
	UNAUTHORIZED("AUTH_008"),
	INTERNAL_ERROR("SYS_002");

	private final String code;

	SystemErrorCode(String code) {
		this.code = code;
	}
}
