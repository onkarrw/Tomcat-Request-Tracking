package com.analytics.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;

/**
 * Common contract for authentication flows (OAuth, credentials login, …).
 * Implementations validate identity, then establish an application session.
 */
public interface AuthFlow {

	/**
	 * Persist JWT in session + cookie and populate the SecurityContext.
	 */
	void establishSession(
			String subject,
			Map<String, Object> extra,
			HttpServletRequest request,
			HttpServletResponse response);
}
