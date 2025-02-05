package com.analytics.config;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

public class InternalIngestApiKeyFilter implements Filter {

	public static final String HEADER = "X-Analytics-Internal-Key";

	private final AnalyticsInternalIngestProperties properties;

	public InternalIngestApiKeyFilter(AnalyticsInternalIngestProperties properties) {
		this.properties = properties;
	}

	@Override
	public void doFilter(jakarta.servlet.ServletRequest request, jakarta.servlet.ServletResponse response, FilterChain chain)
			throws IOException, ServletException {
		var req = (HttpServletRequest) request;
		var res = (HttpServletResponse) response;
		if (!"POST".equalsIgnoreCase(req.getMethod())) {
			chain.doFilter(request, response);
			return;
		}
		String fullPath = req.getRequestURI();
		String expected = req.getContextPath() + properties.getPath();
		if (!expected.equals(fullPath)) {
			chain.doFilter(request, response);
			return;
		}
		String expectedKey = properties.getApiKey();
		if (expectedKey != null && !expectedKey.isBlank()) {
			String key = req.getHeader(HEADER);
			if (key == null || !key.equals(expectedKey)) {
				res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
				res.setContentType("application/json");
				res.getWriter().write("{\"error\":\"unauthorized\"}");
				return;
			}
		}
		chain.doFilter(request, response);
	}
}
