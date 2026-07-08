package com.analytics.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;

/**
 * Parent for login-flow services. Delegates session establishment to {@link AuthSessionService}
 * so OAuth and credentials login share one implementation.
 */
public abstract class AbstractAuthFlowService implements AuthFlow {

	private final AuthSessionService authSessionService;

	protected AbstractAuthFlowService(AuthSessionService authSessionService) {
		this.authSessionService = authSessionService;
	}

	@Override
	public final void establishSession(
			String subject,
			Map<String, Object> extra,
			HttpServletRequest request,
			HttpServletResponse response) {
		authSessionService.setTokenInSession(subject, extra, request, response);
	}
}
