package com.analytics.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "analytics.internal-ingestion")
public class AnalyticsInternalIngestProperties {

	private static final String DEFAULT_PATH = "/internal/ingest";

	private boolean enabled = false;
	/** Shared secret for header X-Analytics-Internal-Key. If blank, the ingest endpoint does not require the header (dev only). */
	private String apiKey = "";
	/** POST path on this Spring Boot app (not your Tomcat webapp path). Blank uses /internal/ingest. */
	private String path = DEFAULT_PATH;

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public String getApiKey() {
		return apiKey;
	}

	public void setApiKey(String apiKey) {
		this.apiKey = apiKey;
	}

	public String getPath() {
		if (path == null || path.isBlank()) {
			return DEFAULT_PATH;
		}
		String p = path.trim();
		if (!p.startsWith("/")) {
			p = "/" + p;
		}
		return p;
	}

	public void setPath(String path) {
		this.path = path;
	}
}
